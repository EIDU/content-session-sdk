package com.eidu.contentsession.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.eidu.integration.ContentSessionOutcome;
import org.junit.jupiter.api.Test;

class SessionClockTest {

    private long now = 1_000;
    private final SessionClock clock = new SessionClock(() -> now, 60_000, 10_000);

    @Test
    void countsOnlyResumedTime() {
        clock.resume();
        now += 5_000;
        clock.pause();
        now += 100_000; // in the background
        clock.resume();
        now += 2_000;
        assertEquals(7_000, clock.foregroundDurationInMs());
        assertEquals(53_000, clock.timeLeftInMs());
    }

    @Test
    void pauseAndResumeTwiceChangeNothing() {
        clock.resume();
        clock.resume();
        now += 1_000;
        clock.pause();
        clock.pause();
        now += 1_000;
        assertEquals(1_000, clock.foregroundDurationInMs());
    }

    @Test
    void endsWithTimeUpWhenTheRemainingTimeIsUsed() {
        clock.resume();
        for (int i = 0; i < 59; i++) {
            now += 1_000;
            clock.touch();
            assertNull(clock.dueOutcome());
        }
        now += 1_000;
        assertEquals(ContentSessionOutcome.TimeUp, clock.dueOutcome());
        assertEquals(0, clock.timeLeftInMs());
    }

    @Test
    void endsWithTimeoutInactivityAfterTheTimeoutWithoutATouch() {
        clock.resume();
        now += 9_999;
        assertNull(clock.dueOutcome());
        now += 1;
        assertEquals(ContentSessionOutcome.TimeoutInactivity, clock.dueOutcome());
    }

    @Test
    void aTouchRestartsTheInactivityCount() {
        clock.resume();
        now += 8_000;
        clock.touch();
        now += 8_000;
        assertNull(clock.dueOutcome());
        assertEquals(8_000, clock.inactiveForInMs());
    }

    @Test
    void timeInTheBackgroundDoesntCountAsInactivity() {
        clock.resume();
        now += 6_000;
        clock.pause();
        now += 60_000;
        clock.resume();
        now += 3_000;
        assertNull(clock.dueOutcome());
        assertEquals(9_000, clock.inactiveForInMs());
    }

    @Test
    void timeUpWinsOverInactivity() {
        SessionClock shortSession = new SessionClock(() -> now, 5_000, 5_000);
        shortSession.resume();
        now += 5_000;
        assertEquals(ContentSessionOutcome.TimeUp, shortSession.dueOutcome());
    }
}
