package com.eidu.contentsession.demo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.integration.ContentSessionLimits;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Collects what the learner did in the session, and writes it as the result's {@code
 * additionalData}.
 *
 * <p>The shape follows the README's {@code activities} list: one activity per round, with its
 * outcome, score and foreground time. Each activity also lists its events, using the {@code Action}
 * and {@code Evaluation} event types of EIDU's own learning apps:
 *
 * <pre>{@code
 * {
 *   "app": "count-with-twiga", "appVersion": "0.2.0", "grade": "Grade2",
 *   "lessonAtStart": 3, "lessonAtEnd": 4, "resets": 0,
 *   "activities": [
 *     { "id": "lesson-3", "type": "lesson", "attempt": 2, "outcome": "Passed", "completed": true,
 *       "score": 0.83, "correct": 5, "incorrect": 1,
 *       "timeStartInMs": 1200, "foregroundDurationInMs": 17400,
 *       "events": [
 *         { "time": 2100, "type": "Action", "payload": { "type": "Tap", "objectId": "answer1" } },
 *         { "time": 2110, "type": "Evaluation", "payload": { "index": 0,
 *             "question": "count 6 mango", "answer": "6", "evaluation": "Correct" } } ] } ] }
 * }</pre>
 *
 * <p><b>Staying under the limit.</b> {@code additionalData} may be at most 32 KB, and a long
 * session with every tap could pass that. Before returning, the report drops the events of the
 * oldest rounds until it's under {@link #TARGET_MAX_BYTES}, keeps every round's summary, and sets
 * {@code "eventsTruncated": true}.
 */
public final class SessionReport {

    /** Kept under three quarters of the 32 KB limit, so it never comes close to it. */
    public static final int TARGET_MAX_BYTES = 24_000;

    /** One round. */
    public final class Activity {
        @NonNull private final String lessonId;
        private final int attempt;
        private final long timeStartInMs;
        @NonNull private final JSONArray events = new JSONArray();
        @Nullable private Round.Outcome outcome;
        private int correct;
        private int incorrect;
        private long foregroundDurationInMs;
        private int evaluations = 0;

        Activity(@NonNull String lessonId, int attempt, long timeStartInMs) {
            this.lessonId = lessonId;
            this.attempt = attempt;
            this.timeStartInMs = timeStartInMs;
        }

        /**
         * Records a tap.
         *
         * @param timeInMs Foreground time since the round started.
         * @param objectId What was tapped, for example {@code answer1}.
         */
        public void tap(long timeInMs, @NonNull String objectId) {
            JSONObject payload = new JSONObject();
            put(payload, "type", "Tap");
            put(payload, "objectId", objectId);
            addEvent(timeInMs, "Action", payload);
        }

        /**
         * Records whether an answer was right.
         *
         * @param timeInMs Foreground time since the round started.
         * @param question The question, see {@link Question#label()}.
         * @param answer The answer given.
         * @param right Whether it was right.
         */
        public void evaluation(
                long timeInMs, @NonNull String question, @NonNull String answer, boolean right) {
            JSONObject payload = new JSONObject();
            put(payload, "index", evaluations++);
            put(payload, "question", question);
            put(payload, "answer", answer);
            put(payload, "evaluation", right ? "Correct" : "Incorrect");
            addEvent(timeInMs, "Evaluation", payload);
        }

        /**
         * Ends the round. Only the first call counts.
         *
         * @param outcome How it ended.
         * @param round The round, for its counts.
         * @param foregroundDurationInMs Its foreground time.
         */
        public void finish(
                @NonNull Round.Outcome outcome, @NonNull Round round, long foregroundDurationInMs) {
            if (this.outcome != null) return;
            this.outcome = outcome;
            this.correct = round.correct();
            this.incorrect = round.incorrect();
            this.foregroundDurationInMs = foregroundDurationInMs;
        }

        /**
         * Returns whether the round has ended.
         *
         * @return True after {@link #finish}.
         */
        public boolean isFinished() {
            return outcome != null;
        }

        private void addEvent(long timeInMs, String type, JSONObject payload) {
            JSONObject event = new JSONObject();
            put(event, "time", timeInMs);
            put(event, "type", type);
            put(event, "payload", payload);
            events.put(event);
        }

        @NonNull
        JSONObject toJson(boolean withEvents) {
            JSONObject json = new JSONObject();
            Round.Outcome kept = outcome != null ? outcome : Round.Outcome.Interrupted;
            int answers = correct + incorrect;
            put(json, "id", lessonId);
            put(json, "type", "lesson");
            put(json, "attempt", attempt);
            put(json, "outcome", kept.name());
            put(json, "completed", kept == Round.Outcome.Passed);
            put(json, "score", answers == 0 ? 0.0 : Math.round(100.0 * correct / answers) / 100.0);
            put(json, "correct", correct);
            put(json, "incorrect", incorrect);
            put(json, "timeStartInMs", timeStartInMs);
            put(json, "foregroundDurationInMs", foregroundDurationInMs);
            if (withEvents) put(json, "events", events);
            return json;
        }
    }

    @NonNull private final String appVersion;
    @Nullable private final String grade;
    private final int lessonAtStart;
    @NonNull private final List<Activity> activities = new ArrayList<>();

    /**
     * Starts a report.
     *
     * @param appVersion The app's version name.
     * @param grade {@code learningScopes.grade} from the launch.
     * @param lessonAtStart The lesson the learner started the session on.
     */
    public SessionReport(@NonNull String appVersion, @Nullable String grade, int lessonAtStart) {
        this.appVersion = appVersion;
        this.grade = grade;
        this.lessonAtStart = lessonAtStart;
    }

    /**
     * Starts recording a round.
     *
     * @param lessonId The lesson's ID.
     * @param timeStartInMs The session's foreground time when the round started.
     * @return The activity to record the round's events in.
     */
    @NonNull
    public Activity startActivity(@NonNull String lessonId, long timeStartInMs) {
        int attempt = 1;
        for (Activity activity : activities) if (activity.lessonId.equals(lessonId)) attempt++;
        Activity activity = new Activity(lessonId, attempt, timeStartInMs);
        activities.add(activity);
        return activity;
    }

    /**
     * Writes the report as {@code additionalData}, under {@link #TARGET_MAX_BYTES}.
     *
     * @param lessonAtEnd The lesson the learner ends the session on.
     * @param resets The learner's resets at the end of the session.
     * @return A JSON object.
     */
    @NonNull
    public String toJson(int lessonAtEnd, int resets) {
        int withoutEvents = 0;
        int dropped = 0;
        while (true) {
            String json = toJson(lessonAtEnd, resets, withoutEvents, dropped);
            if (ContentSessionLimits.utf8SizeInBytes(json) < TARGET_MAX_BYTES) return json;
            if (withoutEvents < activities.size()) withoutEvents++;
            else if (dropped < activities.size()) dropped++;
            else return json;
        }
    }

    private String toJson(int lessonAtEnd, int resets, int withoutEvents, int dropped) {
        JSONObject root = new JSONObject();
        put(root, "app", "count-with-twiga");
        put(root, "appVersion", appVersion);
        put(root, "grade", grade == null ? JSONObject.NULL : grade);
        put(root, "lessonAtStart", lessonAtStart);
        put(root, "lessonAtEnd", lessonAtEnd);
        put(root, "resets", resets);
        if (withoutEvents > 0) put(root, "eventsTruncated", true);
        // Only in an extremely long session: even the summaries didn't fit.
        if (dropped > 0) put(root, "activitiesDropped", dropped);
        JSONArray list = new JSONArray();
        for (int i = dropped; i < activities.size(); i++)
            list.put(activities.get(i).toJson(i >= withoutEvents));
        put(root, "activities", list);
        return root.toString();
    }

    private static void put(JSONObject json, String key, Object value) {
        try {
            json.put(key, value);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
