package com.eidu.contentsession.demo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.integration.ContentSessionOutcome;

/**
 * Counts a content session's foreground time, and the foreground time since the learner last
 * touched the screen.
 *
 * <p>Only time while the session activity is resumed counts: call {@link #resume()} from {@code
 * onResume}, {@link #pause()} from {@code onPause} and {@link #touch()} on every touch. Check
 * {@link #dueOutcome()} regularly while resumed, for example every 100 ms.
 *
 * <p>This class has no Android code, so it can be unit-tested and copied into any app.
 */
public final class SessionClock {

    /** Where the time comes from: {@code SystemClock::elapsedRealtime} in the app. */
    public interface TimeSource {
        /**
         * Returns a monotonic time.
         *
         * @return Milliseconds since an arbitrary start.
         */
        long nowInMs();
    }

    private static final long PAUSED = -1;

    @NonNull private final TimeSource timeSource;
    private final long remainingForegroundTimeInMs;
    private final long inactivityTimeoutInMs;

    private long foregroundBeforeResumeInMs = 0;
    private long resumedAtInMs = PAUSED;
    private long foregroundAtLastTouchInMs = 0;

    /**
     * Creates a paused clock.
     *
     * @param timeSource Where the time comes from.
     * @param remainingForegroundTimeInMs From the launch: the session ends with {@code TimeUp} once
     *     this much foreground time is used.
     * @param inactivityTimeoutInMs From the launch: the session ends with {@code TimeoutInactivity}
     *     after this much foreground time without a touch.
     */
    public SessionClock(
            @NonNull TimeSource timeSource,
            long remainingForegroundTimeInMs,
            long inactivityTimeoutInMs) {
        this.timeSource = timeSource;
        this.remainingForegroundTimeInMs = remainingForegroundTimeInMs;
        this.inactivityTimeoutInMs = inactivityTimeoutInMs;
    }

    /** Starts counting, when the session activity is resumed. */
    public void resume() {
        if (resumedAtInMs == PAUSED) resumedAtInMs = timeSource.nowInMs();
    }

    /** Stops counting, when the session activity is paused. */
    public void pause() {
        if (resumedAtInMs == PAUSED) return;
        foregroundBeforeResumeInMs += timeSource.nowInMs() - resumedAtInMs;
        resumedAtInMs = PAUSED;
    }

    /** Restarts the inactivity count, on every touch. */
    public void touch() {
        foregroundAtLastTouchInMs = foregroundDurationInMs();
    }

    /**
     * Returns the foreground time so far: the value for {@code foregroundDurationInMs}.
     *
     * @return Milliseconds of foreground time.
     */
    public long foregroundDurationInMs() {
        long current = resumedAtInMs == PAUSED ? 0 : timeSource.nowInMs() - resumedAtInMs;
        return foregroundBeforeResumeInMs + current;
    }

    /**
     * Returns the foreground time left in the session, for the clock on screen.
     *
     * @return Milliseconds, never negative.
     */
    public long timeLeftInMs() {
        return Math.max(0, remainingForegroundTimeInMs - foregroundDurationInMs());
    }

    /**
     * Returns the foreground time since the last touch.
     *
     * @return Milliseconds.
     */
    public long inactiveForInMs() {
        return foregroundDurationInMs() - foregroundAtLastTouchInMs;
    }

    /**
     * Returns how the session must end now, if it must.
     *
     * @return {@code TimeUp} when the remaining time is used, else {@code TimeoutInactivity} when
     *     the inactivity timeout has passed, else null.
     */
    @Nullable
    public ContentSessionOutcome dueOutcome() {
        if (foregroundDurationInMs() >= remainingForegroundTimeInMs)
            return ContentSessionOutcome.TimeUp;
        if (inactiveForInMs() >= inactivityTimeoutInMs)
            return ContentSessionOutcome.TimeoutInactivity;
        return null;
    }
}
