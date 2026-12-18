/*
    This file is part of Bodhi Timer.

    Bodhi Timer is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Bodhi Timer is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with Bodhi Timer.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.yuttadhammo.BodhiTimer.Animation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import org.yuttadhammo.BodhiTimer.Animation.TimerAnimation.TimerDrawing
import org.yuttadhammo.BodhiTimer.R
import org.yuttadhammo.BodhiTimer.Util.Settings
import timber.log.Timber
import java.io.IOException


internal class BodhiLeaf(context: Context) : TimerDrawing {
    private val mBitmap: Bitmap
    private val mWidth: Int
    private val mHeight: Int
    private val mProgressPaint: Paint = Paint()
    private var isCustom: Boolean = false

    init {
        mProgressPaint.color = Color.BLACK
        mProgressPaint.alpha = 255
        mProgressPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)

        val custom = if (Settings.customBmp && Settings.bmpUri.isNotBlank()) {
            loadImage(context, Uri.parse(Settings.bmpUri))
        } else null
        isCustom = custom != null
        mBitmap = custom ?: BitmapFactory.decodeResource(context.resources, R.drawable.leaf)
        mHeight = mBitmap.height
        mWidth = mBitmap.width
    }

    private fun loadImage(context: Context, uri: Uri): Bitmap? {
        // A document may disappear or its grant may be revoked between app launches.
        val resolver = context.contentResolver
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            val maxSide = maxOf(options.outWidth, options.outHeight)
            while (maxSide / options.inSampleSize > 2048) {
                options.inSampleSize *= 2
            }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (e: IOException) {
            Timber.w(e)
            null
        } catch (e: SecurityException) {
            Timber.w(e)
            null
        }
    }

    /**
     * Updates the image to be in sync with the current time
     *
     * @param time in milliseconds
     * @param max  the original time set in milliseconds
     */
    override fun updateImage(canvas: Canvas, time: Int, max: Int) {
        canvas.save()
        val w = canvas.clipBounds.width()
        val h = canvas.clipBounds.height()
        val rs = Rect(0, 0, mWidth, mHeight)
        val rd: Rect
        if (mHeight.toLong() * w > h.toLong() * mWidth) { // image skinnier than canvas
            val nWidth = (mWidth * (h.toFloat() / mHeight.toFloat())).toInt()
            val shift = (w - nWidth) / 2
            rd = Rect(shift, 0, nWidth + shift, h)
        } else { // image fatter than or equal to canvas
            val nHeight = (mHeight * (w.toFloat() / mWidth.toFloat())).toInt()
            var shift = (h - nHeight) / 2
            // Special tweak to visually center the leaf image:
            if (!isCustom) shift -= 90
            rd = Rect(0, shift, w, nHeight + shift)
        }

        val p = if (max != 0) (time / max.toFloat()) else 0F
        val alpha = (255 - 255 * p).toInt()
        val color = Paint()
        color.alpha = alpha
        canvas.drawBitmap(mBitmap, rs, rd, color)
        canvas.restore()
    }

    override fun configure(isEditMode: Boolean) {
        // Void
    }
}