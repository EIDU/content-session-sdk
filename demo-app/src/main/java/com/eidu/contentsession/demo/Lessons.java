package com.eidu.contentsession.demo;

import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The six lessons, read from {@code assets/lessons/lessons.json}. */
public final class Lessons {

    /** How many lessons there are. */
    public static final int COUNT = 6;

    /** What a lesson asks. */
    public enum Kind {
        /** "How many?": count one group. */
        count,
        /** "Which group has more?": pick one of three groups. */
        more,
        /** "How many altogether?": add two groups. */
        add
    }

    /** One lesson. */
    public static final class Lesson {
        /** For example {@code lesson-3}, as in additionalData. */
        @NonNull public final String id;

        /** 1 to {@link #COUNT}. */
        public final int number;

        /** For the lesson map, for example "Count to 7". */
        @NonNull public final String title;

        /** What the lesson asks. */
        @NonNull public final Kind kind;

        /** The largest number in a question. */
        public final int max;

        /** The pictures the lesson counts, as names in {@code assets/lessons/pictures}. */
        @NonNull public final List<String> pictures;

        Lesson(
                @NonNull String id,
                int number,
                @NonNull String title,
                @NonNull Kind kind,
                int max,
                @NonNull List<String> pictures) {
            this.id = id;
            this.number = number;
            this.title = title;
            this.kind = kind;
            this.max = max;
            this.pictures = Collections.unmodifiableList(new ArrayList<>(pictures));
        }
    }

    /** Foreground time of one round. */
    public final long roundDurationInMs;

    /** Right answers that pass a round. */
    public final int correctToPass;

    /** The lessons, in order. */
    @NonNull public final List<Lesson> lessons;

    Lessons(long roundDurationInMs, int correctToPass, @NonNull List<Lesson> lessons) {
        this.roundDurationInMs = roundDurationInMs;
        this.correctToPass = correctToPass;
        this.lessons = Collections.unmodifiableList(new ArrayList<>(lessons));
    }

    /**
     * Returns a lesson by number.
     *
     * @param number 1 to {@link #COUNT}.
     * @return The lesson.
     */
    @NonNull
    public Lesson lesson(int number) {
        return lessons.get(number - 1);
    }

    /**
     * Reads {@code lessons.json}.
     *
     * @param json The file's content.
     * @return The lessons.
     * @throws JSONException If the file is broken or doesn't have {@link #COUNT} lessons.
     */
    @NonNull
    public static Lessons parse(@NonNull String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray array = root.getJSONArray("lessons");
        if (array.length() != COUNT)
            throw new JSONException("Expected " + COUNT + " lessons, got " + array.length());
        List<Lesson> lessons = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            JSONArray pictures = item.getJSONArray("pictures");
            List<String> names = new ArrayList<>();
            for (int p = 0; p < pictures.length(); p++) names.add(pictures.getString(p));
            if (names.isEmpty()) throw new JSONException("Lesson " + (i + 1) + " has no pictures");
            Kind kind;
            try {
                kind = Kind.valueOf(item.getString("kind"));
            } catch (IllegalArgumentException e) {
                throw new JSONException("Unknown kind: " + item.getString("kind"));
            }
            lessons.add(
                    new Lesson(
                            item.getString("id"),
                            i + 1,
                            item.getString("title"),
                            kind,
                            item.getInt("max"),
                            names));
        }
        return new Lessons(
                root.getLong("roundDurationInMs"), root.getInt("correctToPass"), lessons);
    }
}
