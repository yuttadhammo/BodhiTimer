package org.yuttadhammo.BodhiTimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.yuttadhammo.BodhiTimer.Const.SessionTypes
import org.yuttadhammo.BodhiTimer.Models.TimerList

class TimerListTest {
    @Test
    fun preservesSilentPreparationAndLegacySoundEntries() {
        val session = TimerList("5000##PREPARATION^30000#sys_def^45000#content://provider/sound#REAL")
        assertEquals(SessionTypes.PREPARATION, session.timers.first().sessionType)
        assertEquals("", session.timers.first().uri)
        assertEquals(3, session.timers.size)
        assertEquals(session.timers, TimerList(session.string).timers)
    }

    @Test
    fun skipsMalformedOrNonPositiveIntervals() {
        assertTrue(TimerList("broken^0#^1500^-1#file^").timers.isEmpty())
        assertEquals(5000, TimerList("invalid^5000#").timers.single().duration)
    }

    @Test
    fun deepLinksCannotOverflowMilliseconds() {
        val list = TimerList.fromSeconds("1,0,-2,invalid,2147484,2147483647,120")
        assertEquals(listOf(1000, 120000), list.timers.map { it.duration })
    }
}
