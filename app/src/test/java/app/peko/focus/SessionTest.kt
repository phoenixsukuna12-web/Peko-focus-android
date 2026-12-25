package app.peko.focus

import org.junit.Assert.*
import org.junit.Test

class SessionTest {

    @Test
    fun startBeginsFirstPhase() {
        val session = Session(
            phases = listOf(
                Phase(25 * 60 * 1000L, true),
                Phase(5 * 60 * 1000L, false)
            )
        )

        session.start(1000L)

        assertTrue(session.running)
        assertFalse(session.paused)
        assertEquals(0, session.index)
        assertEquals(25 * 60 * 1000L + 1000L, session.endAt)
    }

    @Test
    fun pauseStoresRemainingTime() {
        val session = Session(
            phases = listOf(Phase(60_000L, true))
        )

        session.start(1000L)
        session.pause(21_000L)

        assertFalse(session.running)
        assertTrue(session.paused)
        assertEquals(40_000L, session.remainingMs)
    }

    @Test
    fun resumeRestoresCountdown() {
        val session = Session(
            phases = listOf(Phase(60_000L, true))
        )

        session.start(1000L)
        session.pause(21_000L)
        session.resume(30_000L)

        assertTrue(session.running)
        assertFalse(session.paused)
        assertEquals(70_000L, session.endAt)
    }

    @Test
    fun advanceFinishesAfterLastPhase() {
        val session = Session(
            phases = listOf(
                Phase(60_000L, true),
                Phase(30_000L, false)
            )
        )

        session.start(1000L)
        session.advance(61_000L)

        assertEquals(1, session.index)
        assertTrue(session.running)

        session.advance(91_000L)

        assertFalse(session.running)
        assertFalse(session.paused)
        assertEquals(2, session.index)
    }
}
