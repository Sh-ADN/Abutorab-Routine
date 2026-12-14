package com.abutorab.routine

import com.abutorab.routine.ui.nextRetryDelayMillis
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryDelayTest {

    @Test
    fun nextRetryDelayMillisFollowsBackoffLadderAndCapsAt30Seconds() {
        assertEquals(3_000L, nextRetryDelayMillis(0))
        assertEquals(6_000L, nextRetryDelayMillis(1))
        assertEquals(12_000L, nextRetryDelayMillis(2))
        assertEquals(24_000L, nextRetryDelayMillis(3))
        assertEquals(30_000L, nextRetryDelayMillis(4))
        assertEquals(30_000L, nextRetryDelayMillis(5))
        assertEquals(30_000L, nextRetryDelayMillis(100))
        assertEquals(3_000L, nextRetryDelayMillis(-1))
    }
}
