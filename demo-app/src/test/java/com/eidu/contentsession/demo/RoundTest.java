package com.eidu.contentsession.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Collections;
import org.junit.jupiter.api.Test;

class RoundTest {

    private static final Lessons.Lesson LESSON =
            new Lessons.Lesson(
                    "lesson-1",
                    1,
                    "Count to 3",
                    Lessons.Kind.count,
                    3,
                    Collections.singletonList("mango"));

    private final Round round = new Round(LESSON, 10_000, 20_000, 5);

    @Test
    void fiveRightAnswersInTimePass() {
        for (int i = 0; i < 4; i++) round.answer(true, 11_000 + i * 1_000);
        round.answer(false, 15_500);
        assertNull(round.outcomeAt(16_000));
        round.answer(true, 16_000);
        assertEquals(Round.Outcome.Passed, round.outcomeAt(16_000));
        assertEquals(5, round.correct());
        assertEquals(1, round.incorrect());
    }

    @Test
    void theRoundEndsNotPassedWhenTheTimeIsUp() {
        for (int i = 0; i < 4; i++) round.answer(true, 11_000);
        assertNull(round.outcomeAt(29_999));
        assertEquals(Round.Outcome.NotPassed, round.outcomeAt(30_000));
    }

    @Test
    void answersAfterTheRoundEndedDontCount() {
        round.answer(true, 31_000);
        assertEquals(0, round.correct());
        for (int i = 0; i < 6; i++) round.answer(true, 12_000);
        assertEquals(5, round.correct());
    }

    @Test
    void timeIsTheSessionsForegroundTimeSinceTheStart() {
        assertEquals(0, round.elapsedInMs(9_000));
        assertEquals(5_000, round.elapsedInMs(15_000));
        assertEquals(20_000, round.elapsedInMs(99_000));
        assertEquals(0.75f, round.timeLeftFraction(15_000), 0.0001);
        assertEquals(0f, round.timeLeftFraction(40_000), 0.0001);
    }
}
