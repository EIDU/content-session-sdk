package com.eidu.contentsession.demo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * One try at a lesson: a fixed amount of foreground time, in which the learner needs a number of
 * right answers to pass.
 *
 * <p>Times are the session's foreground time ({@link SessionClock#foregroundDurationInMs()}), so a
 * round stops counting while the app is in the background.
 */
public final class Round {

    /** How a round ended, as reported in {@code additionalData}. */
    public enum Outcome {
        /** Enough right answers in time: the learner moves on to the next lesson. */
        Passed,
        /** Time ran out first: the learner stays on the lesson. */
        NotPassed,
        /** The session ended during the round, for example on time up. Doesn't count as a try. */
        Interrupted
    }

    @NonNull public final Lessons.Lesson lesson;
    private final long startedAtInMs;
    private final long durationInMs;
    private final int correctToPass;
    private int correct = 0;
    private int incorrect = 0;

    /**
     * Starts a round.
     *
     * @param lesson The lesson.
     * @param startedAtInMs The session's foreground time now.
     * @param durationInMs The round's length in foreground time.
     * @param correctToPass Right answers that pass the round.
     */
    public Round(
            @NonNull Lessons.Lesson lesson,
            long startedAtInMs,
            long durationInMs,
            int correctToPass) {
        this.lesson = lesson;
        this.startedAtInMs = startedAtInMs;
        this.durationInMs = durationInMs;
        this.correctToPass = correctToPass;
    }

    /**
     * Counts an answer. Answers after the round has ended don't count.
     *
     * @param right Whether the answer was right.
     * @param nowInMs The session's foreground time now.
     */
    public void answer(boolean right, long nowInMs) {
        if (outcomeAt(nowInMs) != null) return;
        if (right) correct++;
        else incorrect++;
    }

    /**
     * Returns how the round has ended, if it has.
     *
     * @param nowInMs The session's foreground time now.
     * @return {@code Passed} once enough answers are right, {@code NotPassed} once the time is up,
     *     else null.
     */
    @Nullable
    public Outcome outcomeAt(long nowInMs) {
        if (correct >= correctToPass) return Outcome.Passed;
        if (elapsedInMs(nowInMs) >= durationInMs) return Outcome.NotPassed;
        return null;
    }

    /**
     * Returns the foreground time since the round started.
     *
     * @param nowInMs The session's foreground time now.
     * @return Milliseconds, at most the round's length.
     */
    public long elapsedInMs(long nowInMs) {
        return Math.min(durationInMs, Math.max(0, nowInMs - startedAtInMs));
    }

    /**
     * Returns how much of the round's time is left, for the bar on screen.
     *
     * @param nowInMs The session's foreground time now.
     * @return 1 at the start, 0 when the time is up.
     */
    public float timeLeftFraction(long nowInMs) {
        return 1f - (float) elapsedInMs(nowInMs) / durationInMs;
    }

    /** The session's foreground time when the round started. */
    public long startedAtInMs() {
        return startedAtInMs;
    }

    /** Right answers so far. */
    public int correct() {
        return correct;
    }

    /** Wrong answers so far. */
    public int incorrect() {
        return incorrect;
    }

    /** Right answers that pass the round. */
    public int correctToPass() {
        return correctToPass;
    }
}
