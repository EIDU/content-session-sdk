package com.eidu.contentsession.demo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Where a learner is, and how the demo app turns that into progress records and back.
 *
 * <p>A record looks like {@code {"v":1,"resets":0,"lesson":3}}:
 *
 * <ul>
 *   <li>{@code lesson} is the lesson the learner is on, 1 to 6, or 7 once all six are passed.
 *   <li>{@code resets} counts how often the learner's progress was started over.
 * </ul>
 *
 * <p><b>Combining records.</b> The school app passes the learner's most recent records, from any
 * device, oldest first. Records from two devices can arrive in any order, or late. So the app
 * doesn't take the newest record: it takes the record with the highest {@code resets}, and of those
 * the highest {@code lesson}. Every device reaches the same answer from the same records.
 *
 * <p><b>Start over.</b> Records are only ever added; nobody can delete one. So "Start over" can't
 * remove the old records. It returns a new record with {@code resets} one higher and {@code lesson}
 * back at the start, which outranks every older record. The cost: a reset wins over progress made
 * on another device before the reset reached it.
 *
 * <p>This class has no Android code apart from {@code org.json}, so it can be unit-tested.
 */
public final class Progress {

    /** The record format's version, {@code v}. */
    public static final int RECORD_VERSION = 1;

    /** {@link #lesson} once every lesson is passed. */
    public static final int ALL_DONE = Lessons.COUNT + 1;

    /** How often the learner's progress was started over. */
    public final int resets;

    /** The lesson the learner is on, 1 to {@link Lessons#COUNT}, or {@link #ALL_DONE}. */
    public final int lesson;

    Progress(int resets, int lesson) {
        this.resets = resets;
        this.lesson = lesson;
    }

    /**
     * Returns the lesson a new learner starts at.
     *
     * @param grade {@code learningScopes.grade} from the launch.
     * @return 1 for {@code PP1}, {@code PP2} or no grade, and 3 from {@code Grade1} up.
     */
    public static int startLesson(@Nullable String grade) {
        return grade != null && grade.startsWith("Grade") ? 3 : 1;
    }

    /**
     * Works out where a learner is from the records the launch passed.
     *
     * @param records {@code progressRecords} from the launch, oldest first, maybe empty.
     * @param grade {@code learningScopes.grade} from the launch.
     * @return The record that outranks all others, or a new learner's start if none can be read.
     */
    @NonNull
    public static Progress fromRecords(@NonNull List<String> records, @Nullable String grade) {
        Progress best = null;
        for (String record : records) {
            Progress progress = parse(record);
            if (progress != null && (best == null || progress.outranks(best))) best = progress;
        }
        return best != null ? best : new Progress(0, startLesson(grade));
    }

    /**
     * Reads one record. Records this version can't read, for example from a newer format or a
     * broken one, are skipped rather than failing the session.
     *
     * @param record A progress record.
     * @return The progress, or null if the record isn't one this version understands.
     */
    @Nullable
    public static Progress parse(@NonNull String record) {
        try {
            JSONObject json = new JSONObject(record);
            if (json.optInt("v", -1) != RECORD_VERSION) return null;
            if (!(json.opt("resets") instanceof Integer)
                    || !(json.opt("lesson") instanceof Integer)) return null;
            int resets = json.getInt("resets");
            int lesson = json.getInt("lesson");
            if (resets < 0 || lesson < 1 || lesson > ALL_DONE) return null;
            return new Progress(resets, lesson);
        } catch (JSONException e) {
            return null;
        }
    }

    /**
     * Returns whether this record wins over another one when combining.
     *
     * @param other Another record.
     * @return True if this one has more resets, or as many resets and a later lesson.
     */
    public boolean outranks(@NonNull Progress other) {
        if (resets != other.resets) return resets > other.resets;
        return lesson > other.lesson;
    }

    /**
     * Returns the progress after the learner passed their current lesson.
     *
     * @return The next lesson, or {@link #ALL_DONE}.
     */
    @NonNull
    public Progress afterPassing() {
        return new Progress(resets, Math.min(ALL_DONE, lesson + 1));
    }

    /**
     * Returns the progress after Start over.
     *
     * @param grade {@code learningScopes.grade} from the launch.
     * @return One more reset, back at the grade's first lesson.
     */
    @NonNull
    public Progress startedOver(@Nullable String grade) {
        return new Progress(resets + 1, startLesson(grade));
    }

    /**
     * Returns whether the learner has passed every lesson.
     *
     * @return True at {@link #ALL_DONE}.
     */
    public boolean isAllDone() {
        return lesson >= ALL_DONE;
    }

    /**
     * Returns the progress record to hand back at the end of the session.
     *
     * @return For example {@code {"v":1,"resets":0,"lesson":3}}, well under 100 bytes.
     */
    @NonNull
    public String toRecord() {
        return "{\"v\":" + RECORD_VERSION + ",\"resets\":" + resets + ",\"lesson\":" + lesson + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Progress)) return false;
        Progress that = (Progress) o;
        return resets == that.resets && lesson == that.lesson;
    }

    @Override
    public int hashCode() {
        return 31 * resets + lesson;
    }

    @NonNull
    @Override
    public String toString() {
        return toRecord();
    }
}
