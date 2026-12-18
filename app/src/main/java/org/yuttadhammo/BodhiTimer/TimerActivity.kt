/*
 * TimerActivity.kt
 * Copyright (C) 2014-2022 BodhiTimer developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.yuttadhammo.BodhiTimer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Observer
import androidx.preference.PreferenceManager
import org.yuttadhammo.BodhiTimer.Animation.TimerAnimation
import org.yuttadhammo.BodhiTimer.Const.SessionTypes
import org.yuttadhammo.BodhiTimer.Const.TimerState.PAUSED
import org.yuttadhammo.BodhiTimer.Const.TimerState.RUNNING
import org.yuttadhammo.BodhiTimer.Const.TimerState.STOPPED
import org.yuttadhammo.BodhiTimer.Models.AlarmTaskManager
import org.yuttadhammo.BodhiTimer.Models.TimerList
import org.yuttadhammo.BodhiTimer.Util.Settings
import org.yuttadhammo.BodhiTimer.Util.Themes
import org.yuttadhammo.BodhiTimer.Util.Time
import org.yuttadhammo.BodhiTimer.Util.Time.msFromArray
import org.yuttadhammo.BodhiTimer.Util.Time.str2complexTimeString
import org.yuttadhammo.BodhiTimer.Util.Time.str2timeString
import org.yuttadhammo.BodhiTimer.Util.Time.time2Array
import org.yuttadhammo.BodhiTimer.Util.Time.time2humanStr
import timber.log.Timber
import java.io.FileNotFoundException
import java.util.Locale


/**
 * The main activity which shows the timer and allows the user to set the time
 */
class TimerActivity : AppCompatActivity(), View.OnClickListener, OnSharedPreferenceChangeListener {

    private var lastColor: Int = -4

    /**
     * To save having to traverse the view tree
     */
    private lateinit var mPauseButton: ImageButton
    private lateinit var mStopButton: ImageButton
    private lateinit var mSetButton: ImageButton
    private lateinit var mPrefButton: ImageButton
    private lateinit var mTimerAnimation: TimerAnimation
    private lateinit var mTimerLabel: TextView
    private lateinit var mPreviewLabel: TextView

    private lateinit var manager: AlarmTaskManager
    private val notificationsPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) manager.refreshNotification()
    }

    private var context: TimerActivity? = null
    private var themeAtCreation = ""
    private var imageAtCreation = ""
    private var animationIndex = 0
    private var tts: TextToSpeech? = null
    private var lastp = 0f

    /**
     * Called when the activity is first created.
     * { @inheritDoc}
     */
    public override fun onCreate(savedInstanceState: Bundle?) {
        Timber.i("CREATE")
        super.onCreate(savedInstanceState)
        context = this
        manager = (application as BodhiApp).alarmTaskManager

        themeAtCreation = Settings.theme
        imageAtCreation = if (Settings.customBmp) Settings.bmpUri else ""
        Themes.applyTheme(this)

        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(baseContext)
        prefs.registerOnSharedPreferenceChangeListener(this)
        setupObservers()
        prepareUI()

        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            checkForDeepLink(intent)
        }
        if (Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("NotificationsRequested", false) &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            prefs.edit { putBoolean("NotificationsRequested", true) }
            notificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        checkForDeepLink(intent)
    }

    private fun checkForDeepLink(intent: Intent) {
        val data = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || data.scheme != "bodhi" || data.host != "timer") return
        val times = data.getQueryParameter("times") ?: return
        startAdvancedAlarm(TimerList.fromSeconds(times))
    }

    private fun startSelected() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canSchedule()) {
            Toast.makeText(this, R.string.alarm_permission_required, Toast.LENGTH_LONG).show()
            val request = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.fromParts("package", packageName, null))
            try {
                startActivity(request)
            } catch (e: ActivityNotFoundException) {
                Timber.w(e)
            }
            return
        }
        manager.start()
    }

    private fun prepareUI() {
        setContentView(R.layout.main)
        Themes.applyInsets(this)
        mStopButton = findViewById(R.id.stopButton)
        mStopButton.setOnClickListener(this)
        mSetButton = findViewById(R.id.setButton)
        mSetButton.setOnClickListener(this)
        mSetButton.setOnLongClickListener {
            if (Settings.switchTimeMode) showNumberPicker() else startVoiceRecognitionActivity()
            true
        }
        mPauseButton = findViewById(R.id.pauseButton)
        mPauseButton.setOnClickListener(this)
        mPrefButton = findViewById(R.id.prefButton)
        mPrefButton.setOnClickListener(this)
        mTimerLabel = findViewById(R.id.text_top)
        mPreviewLabel = findViewById(R.id.text_preview)
        mTimerAnimation = findViewById(R.id.mainImage)
        mTimerAnimation.setOnClickListener(this)
        animationIndex = Settings.drawingIndex
    }

    private fun setupObservers() {
        // Create the observer which updates the UI.
        val timerLabelObserver = Observer { newTime: String? -> mTimerLabel.text = newTime }
        val previewLabelObserver = Observer { newText: String? -> mPreviewLabel.text = newText }

        val timeLeftObserver = Observer { timeLeft: Int ->
            updateInterfaceWithTime(
                timeLeft,
                manager.curTimerDuration.value!!
            )
        }

        val durationObserver = Observer { duration: Int ->
            updateInterfaceWithTime(
                manager.curTimerLeft.value!!, duration
            )
        }

        val stateObserver = Observer { newState: Int -> hasEnteredState(newState) }

        // Observe the LiveData, passing in this activity as the LifecycleOwner and the observer.
        manager.getTimerText().observe(this, timerLabelObserver)
        manager.getPreviewText().observe(this, previewLabelObserver)
        manager.curTimerDuration.observe(this, durationObserver)
        manager.curTimerLeft.observe(this, timeLeftObserver)
        manager.currentState.observe(this, stateObserver)
    }

    /**
     * {@inheritDoc}
     */
    public override fun onResume() {
        super.onResume()
        if (themeAtCreation != Settings.theme ||
            imageAtCreation != (if (Settings.customBmp) Settings.bmpUri else "")) {
            recreate()
            return
        }
        Timber.i("RESUME")
        volumeControlStream = AudioManager.STREAM_ALARM
        manager.setVisible(true)
        val openPicker = intent.getBooleanExtra("set", false)
        intent.removeExtra("set")
        animationIndex = Settings.drawingIndex
        setupUI()
        if (manager.currentState.value == STOPPED && openPicker) {
            if (Settings.switchTimeMode) startVoiceRecognitionActivity() else showNumberPicker()
        }
    }

    /**
     * { @inheritDoc}
     */
    public override fun onPause() {
        super.onPause()
        Timber.i("PAUSE")
        manager.setVisible(false)
    }

    public override fun onDestroy() {
        Settings.preferences.unregisterOnSharedPreferenceChangeListener(this)
        Timber.d("DESTROY")
        // Close the Text to Speech Library
        if (tts != null) {
            tts!!.stop()
            tts!!.shutdown()
        }
        super.onDestroy()
    }

    private fun setupUI() {
        try {
            mTimerAnimation.index = animationIndex
        } catch (e: FileNotFoundException) {
            Timber.e(e)
        }

        mTimerLabel.isVisible = !Settings.hideTime
        mPreviewLabel.isVisible = !Settings.hideTime

        Timber.i("Configuring animation")
        mTimerAnimation.configure()

        updateFontColor(0F)

        if (Settings.wakeLock) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        if (Settings.fullscreen) bars.hide(WindowInsetsCompat.Type.statusBars())
        else bars.show(WindowInsetsCompat.Type.statusBars())
    }

    /**
     * {@inheritDoc}
     */
    override fun onClick(v: View) {
        when (v.id) {
            R.id.setButton -> {
                Timber.i("Timer", "set button clicked")
                if (Settings.switchTimeMode
                ) startVoiceRecognitionActivity() else showNumberPicker()
            }
            R.id.prefButton -> {
                Timber.i("Timer", "pref button clicked")
                startActivity(Intent(this, SettingsActivity::class.java))
            }
            R.id.pauseButton -> when (manager.currentState.value) {
                RUNNING -> manager.timerPause()
                PAUSED, STOPPED -> startSelected()
            }
            R.id.stopButton -> manager.stop()
        }
    }

    override fun onKeyDown(keycode: Int, e: KeyEvent): Boolean {
        if (keycode == KeyEvent.KEYCODE_MENU) {
            startActivity(Intent(this, SettingsActivity::class.java))
            return true
        }
        return super.onKeyDown(keycode, e)
    }

    private fun showNumberPicker() {
        val view = SlidingPickerDialog(context!!)
        val lastTimePicked = Settings.lastSimpleTime
        view.mTimes = time2Array(lastTimePicked)
        view.setOnConfirm {
            onNumbersPicked(it)
        }
        view.show()
    }

    /**
     * Updates the time
     *
     * @param elapsed  the elapsed time of the current timer
     * @param duration the duration of the current timer
     */
    private fun updateInterfaceWithTime(elapsed: Int, duration: Int) {

        // TODO: This is a hack, to show the full circle after stopped or finished..
        var elapsed = elapsed
        if (elapsed == duration) {
            elapsed = 0
        }
        val p: Float = if (duration != 0) elapsed / duration.toFloat() else 0f
        if (lastp - p < 0.001 && lastp - p > 0) {
            // The change in progress was minimal
            return
        }
        lastp = p

        mTimerAnimation.updateImage(elapsed, duration)
        updateFontColor(p)
    }

    /**
     * Manually handle the font color when using the Fade-In animation
     */
    private fun updateFontColor(p: Float) {
        if (Settings.drawingIndex == 0) {
            findViewById<TextView>(R.id.text_top).setTextColor(Color.WHITE)
            findViewById<TextView>(R.id.text_preview).setTextColor(Color.WHITE)
            findViewById<TextView>(R.id.text_top).setShadowLayer(7f, 1f, 0.8f, Color.parseColor("#B1000000"))
            findViewById<TextView>(R.id.text_preview).setShadowLayer(7f, 1f, 0.8f, Color.parseColor("#B1000000"))
        } else {
            findViewById<TextView>(R.id.text_top).setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            findViewById<TextView>(R.id.text_preview).setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        }
    }

    private fun startSimpleAlarm(time: Int, startAll: Boolean) {
        manager.select(createSimpleTimerList(time))
        if (startAll) startSelected()
    }

    private fun createSimpleTimerList(time: Int): TimerList {
        val prepTime = Settings.preparationTime * 1000
        var preUriString = Settings.preSoundUri
        val tL = TimerList()

        // Add a preparatory timer if the user has set it
        if (prepTime > 0) {
            when (preUriString) {
                "system" -> preUriString = Settings.preSystemUri
                "file" -> preUriString = Settings.preFileUri
            }
            tL.timers.add(TimerList.Timer(prepTime, preUriString, SessionTypes.PREPARATION))
        }

        tL.timers.add(TimerList.Timer(time, "sys_def"))
        return tL
    }

    private fun startAdvancedAlarm(list: TimerList) {
        if (list.timers.isEmpty()) return
        Settings.lastWasSimple = false
        manager.select(list)
        startSelected()
    }

    private fun onNumbersPicked(numbers: IntArray?) {
        if (numbers == null) return
        if (numbers[0] == -1) {
            startAdvancedAlarm(TimerList(Settings.advTimeString))
        } else {
            val time = msFromArray(numbers)
            if (time <= 0) {
                Toast.makeText(this, R.string.enter_duration, Toast.LENGTH_SHORT).show()
                return
            }
            Settings.lastSimpleTime = time
            Settings.lastWasSimple = true
            startSimpleAlarm(time, true)
        }
    }

    private fun hasEnteredState(newState: Int) {
        mPauseButton.contentDescription = getString(when (newState) {
            RUNNING -> R.string.pause
            PAUSED -> R.string.resume_timer
            else -> R.string.start_timer
        })
        when (newState) {
            RUNNING -> {
                mSetButton.visibility = View.GONE
                mStopButton.visibility = View.VISIBLE
                mPauseButton.visibility = View.VISIBLE
                mPauseButton.setImageResource(R.drawable.pause)
                setButtonAlpha(127)
            }
            STOPPED -> {
                mPauseButton.setImageResource(R.drawable.play)
                mStopButton.visibility = View.GONE
                mSetButton.visibility = View.VISIBLE
                setButtonAlpha(255)
            }
            PAUSED -> {
                mSetButton.visibility = View.GONE
                mPauseButton.visibility = View.VISIBLE
                mStopButton.visibility = View.VISIBLE
                mPauseButton.setImageResource(R.drawable.play)
                setButtonAlpha(255)
            }
        }
    }

    private fun setButtonAlpha(i: Int) {
        mPauseButton.imageAlpha = i
        mStopButton.imageAlpha = i
        mPrefButton.imageAlpha = i
    }

    /**
     * Update visual components if preferences have changed
     */
    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        when (key) {
            "PreSoundUri", "PreSystemUri", "PreFileUri", "preparationTime" -> {
                if (manager.currentState.value == STOPPED && Settings.lastWasSimple) {
                    startSimpleAlarm(Settings.lastSimpleTime, false)
                }
            }
        }
    }

    private val VOICE_RECOGNITION_REQUEST_CODE = 1234

    /**
     * Fire an intent to start the speech recognition activity.
     */
    private fun startVoiceRecognitionActivity() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)

            // Display an hint to the user about what he should say.
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.speech_description))

            // Give a hint to the recognizer about what the user is going to say
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            intent.putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                1000
            )

            // Specify how many results you want to receive. The results will be sorted
            // where the first result is the one with higher confidence.
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            startActivityForResult(intent, VOICE_RECOGNITION_REQUEST_CODE)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(
                this,
                getString(R.string.NoVoiceRecognitionInstalled),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Handle the all activities.
     */
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        Timber.v("Got result")
        if (requestCode == VOICE_RECOGNITION_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            onVoiceSpoken(data)
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun onVoiceSpoken(data: Intent) {
        val matches = data.getStringArrayListExtra(
            RecognizerIntent.EXTRA_RESULTS
        )
        for (match in matches.orEmpty()) {
            val match = match.lowercase(Locale.getDefault())
            Timber.d("Got speech: $match")

            var found = false

            if (match.contains(Time.TIME_SEPARATOR)) {
                handleSpeechList(match)
                found = true
            } else {
                val speechTime = str2timeString(this, match)
                if (speechTime != 0) {
                    handleSpeechSimple(speechTime)
                    found = true
                }
            }

            if (found) {
                break
            } else {
                Toast.makeText(
                    this,
                    getString(R.string.speech_not_recognized),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun handleSpeechSimple(speechTime: Int) {
        val values = time2Array(speechTime)
        Toast.makeText(
            this,
            String.format(
                getString(R.string.speech_recognized),
                time2humanStr(this, speechTime)
            ),
            Toast.LENGTH_SHORT
        ).show()
        speakConfirmation(getString(R.string.speech_recognized, time2humanStr(this, speechTime)))
        onNumbersPicked(values)
    }

    private fun handleSpeechList(match: String) {
        val complexTime = str2complexTimeString(this, match)
        if (complexTime.isNotEmpty()) {
            speakConfirmation(getString(R.string.adv_speech_recognized))
            Toast.makeText(
                this,
                getString(R.string.adv_speech_recognized),
                Toast.LENGTH_SHORT
            ).show()
            startAdvancedAlarm(TimerList(complexTime))
        }
    }

    private fun speakConfirmation(text: String) {
        if (!Settings.speakTime) return
        tts?.shutdown()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "timer")
            }
        }
    }
}
