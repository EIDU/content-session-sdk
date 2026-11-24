package com.eidu.contentsession.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import org.junit.jupiter.api.Test;

class QuestionTest {

    private final Random random = new Random(42);

    @Test
    void everyQuestionHasThreeDifferentChoicesAndOneRightAnswer() throws Exception {
        for (Lessons.Lesson lesson : LessonsTest.bundledLessons().lessons) {
            Question previous = null;
            for (int i = 0; i < 300; i++) {
                Question question = Question.next(lesson, previous, random);
                assertEquals(3, question.choices.size(), question.label());
                assertEquals(3, new HashSet<>(question.choices).size(), question.label());
                assertTrue(lesson.pictures.contains(question.picture));
                int answer = question.choices.get(question.correctIndex);
                switch (lesson.kind) {
                    case count:
                        assertEquals(1, question.groups.size());
                        assertEquals(question.groups.get(0).intValue(), answer);
                        assertTrue(answer >= 1 && answer <= lesson.max);
                        assertSorted(question);
                        break;
                    case add:
                        assertEquals(2, question.groups.size());
                        assertEquals(question.groups.get(0) + question.groups.get(1), answer);
                        assertTrue(answer <= lesson.max);
                        assertSorted(question);
                        break;
                    case more:
                        assertEquals(question.groups, question.choices);
                        assertEquals(Collections.max(question.groups).intValue(), answer);
                        assertTrue(Collections.max(question.groups) <= lesson.max);
                        break;
                }
                for (int choice : question.choices) assertTrue(choice >= 1 && choice <= 10);
                if (previous != null && lesson.kind != Lessons.Kind.more)
                    assertNotEquals(previous.choices.get(previous.correctIndex).intValue(), answer);
                previous = question;
            }
        }
    }

    @Test
    void theLabelSaysWhatWasAsked() {
        Question question =
                new Question(
                        Lessons.Kind.add,
                        "banana",
                        java.util.Arrays.asList(3, 4),
                        java.util.Arrays.asList(5, 7, 9),
                        1);
        assertEquals("add 3 4 banana", question.label());
    }

    private static void assertSorted(Question question) {
        assertTrue(
                question.choices.get(0) < question.choices.get(1)
                        && question.choices.get(1) < question.choices.get(2),
                question.label());
    }
}
