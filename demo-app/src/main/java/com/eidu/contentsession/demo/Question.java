package com.eidu.contentsession.demo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** One question in a round: the pictures to show and three answers to choose from. */
public final class Question {

    /** What the question asks. */
    @NonNull public final Lessons.Kind kind;

    /** The picture to count, a name in {@code assets/lessons/pictures}. */
    @NonNull public final String picture;

    /**
     * How many pictures each group has: one group to count, two to add, or three to compare (one
     * per answer).
     */
    @NonNull public final List<Integer> groups;

    /** The three answers, in the order shown. */
    @NonNull public final List<Integer> choices;

    /** Which of {@link #choices} is right. */
    public final int correctIndex;

    Question(
            @NonNull Lessons.Kind kind,
            @NonNull String picture,
            @NonNull List<Integer> groups,
            @NonNull List<Integer> choices,
            int correctIndex) {
        this.kind = kind;
        this.picture = picture;
        this.groups = Collections.unmodifiableList(new ArrayList<>(groups));
        this.choices = Collections.unmodifiableList(new ArrayList<>(choices));
        this.correctIndex = correctIndex;
    }

    /**
     * Returns the question as text, for {@code additionalData}.
     *
     * @return For example "count 6 mango", "add 3 4 banana" or "more 2 5 3 ball".
     */
    @NonNull
    public String label() {
        StringBuilder text = new StringBuilder(kind.name());
        for (int group : groups) text.append(' ').append(group);
        return text.append(' ').append(picture).toString();
    }

    /**
     * Makes a new question for a lesson.
     *
     * @param lesson The lesson.
     * @param previous The question before, so the same answer doesn't come twice in a row.
     * @param random The source of randomness.
     * @return The question.
     */
    @NonNull
    public static Question next(
            @NonNull Lessons.Lesson lesson, @Nullable Question previous, @NonNull Random random) {
        String picture = lesson.pictures.get(random.nextInt(lesson.pictures.size()));
        int previousAnswer = previous == null ? -1 : previous.choices.get(previous.correctIndex);
        switch (lesson.kind) {
            case more:
                return more(lesson.max, picture, random);
            case add:
                return add(lesson.max, picture, previousAnswer, random);
            case count:
            default:
                return count(lesson.max, picture, previousAnswer, random);
        }
    }

    private static Question count(int max, String picture, int previousAnswer, Random random) {
        int answer;
        do answer = 1 + random.nextInt(max);
        while (answer == previousAnswer && max > 1);
        List<Integer> group = new ArrayList<>();
        group.add(answer);
        return withChoices(Lessons.Kind.count, picture, group, answer, 1, Math.max(max, 3), random);
    }

    private static Question add(int max, String picture, int previousAnswer, Random random) {
        int first;
        int second;
        do {
            first = 1 + random.nextInt(max - 1);
            second = 1 + random.nextInt(max - first);
        } while (first + second == previousAnswer);
        List<Integer> groups = new ArrayList<>();
        groups.add(first);
        groups.add(second);
        return withChoices(Lessons.Kind.add, picture, groups, first + second, 2, max, random);
    }

    private static Question more(int max, String picture, Random random) {
        List<Integer> counts = new ArrayList<>();
        for (int i = 1; i <= max; i++) counts.add(i);
        Collections.shuffle(counts, random);
        List<Integer> groups = new ArrayList<>(counts.subList(0, 3));
        int correct = groups.indexOf(Collections.max(groups));
        return new Question(Lessons.Kind.more, picture, groups, groups, correct);
    }

    /**
     * Adds two wrong answers between lowest and highest, and sorts the three like a number line.
     */
    private static Question withChoices(
            Lessons.Kind kind,
            String picture,
            List<Integer> groups,
            int answer,
            int lowest,
            int highest,
            Random random) {
        List<Integer> wrong = new ArrayList<>();
        for (int i = lowest; i <= highest; i++) if (i != answer) wrong.add(i);
        Collections.shuffle(wrong, random);
        List<Integer> choices = new ArrayList<>(wrong.subList(0, 2));
        choices.add(answer);
        Collections.sort(choices);
        return new Question(kind, picture, groups, choices, choices.indexOf(answer));
    }
}
