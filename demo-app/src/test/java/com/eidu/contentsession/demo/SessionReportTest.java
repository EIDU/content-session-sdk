package com.eidu.contentsession.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eidu.integration.ContentSessionLimits;
import java.util.Collections;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

class SessionReportTest {

    private static final Lessons.Lesson LESSON =
            new Lessons.Lesson(
                    "lesson-3",
                    3,
                    "Count to 7",
                    Lessons.Kind.count,
                    7,
                    Collections.singletonList("mango"));

    @Test
    void writesTheDesignsShape() throws Exception {
        SessionReport report = new SessionReport("0.2.0", "Grade2", 3);
        Round round = new Round(LESSON, 1_200, 20_000, 5);
        SessionReport.Activity activity = report.startActivity(LESSON.id, 1_200);
        activity.tap(900, "answer1");
        activity.evaluation(910, "count 6 mango", "6", true);
        round.answer(true, 2_110);
        activity.tap(1_800, "answer0");
        activity.evaluation(1_810, "count 2 mango", "3", false);
        round.answer(false, 3_010);
        activity.finish(Round.Outcome.NotPassed, round, 20_000);

        JSONObject json = new JSONObject(report.toJson(4, 0));
        assertEquals("count-with-twiga", json.getString("app"));
        assertEquals("0.2.0", json.getString("appVersion"));
        assertEquals("Grade2", json.getString("grade"));
        assertEquals(3, json.getInt("lessonAtStart"));
        assertEquals(4, json.getInt("lessonAtEnd"));
        assertEquals(0, json.getInt("resets"));
        assertFalse(json.has("eventsTruncated"));

        JSONObject first = json.getJSONArray("activities").getJSONObject(0);
        assertEquals("lesson-3", first.getString("id"));
        assertEquals("lesson", first.getString("type"));
        assertEquals(1, first.getInt("attempt"));
        assertEquals("NotPassed", first.getString("outcome"));
        assertFalse(first.getBoolean("completed"));
        assertEquals(0.5, first.getDouble("score"), 0.001);
        assertEquals(1, first.getInt("correct"));
        assertEquals(1, first.getInt("incorrect"));
        assertEquals(1_200, first.getLong("timeStartInMs"));
        assertEquals(20_000, first.getLong("foregroundDurationInMs"));

        JSONArray events = first.getJSONArray("events");
        assertEquals(4, events.length());
        JSONObject tap = events.getJSONObject(0);
        assertEquals(900, tap.getLong("time"));
        assertEquals("Action", tap.getString("type"));
        assertEquals("Tap", tap.getJSONObject("payload").getString("type"));
        assertEquals("answer1", tap.getJSONObject("payload").getString("objectId"));
        JSONObject evaluation = events.getJSONObject(3).getJSONObject("payload");
        assertEquals("Evaluation", events.getJSONObject(3).getString("type"));
        assertEquals(1, evaluation.getInt("index"));
        assertEquals("count 2 mango", evaluation.getString("question"));
        assertEquals("3", evaluation.getString("answer"));
        assertEquals("Incorrect", evaluation.getString("evaluation"));
    }

    @Test
    void attemptsCountPerLessonAndOpenRoundsAreInterrupted() throws Exception {
        SessionReport report = new SessionReport("0.2.0", null, 1);
        report.startActivity("lesson-1", 0);
        report.startActivity("lesson-2", 20_000);
        report.startActivity("lesson-1", 40_000);

        JSONObject json = new JSONObject(report.toJson(1, 0));
        assertTrue(json.isNull("grade"));
        JSONArray activities = json.getJSONArray("activities");
        assertEquals(1, activities.getJSONObject(0).getInt("attempt"));
        assertEquals(1, activities.getJSONObject(1).getInt("attempt"));
        assertEquals(2, activities.getJSONObject(2).getInt("attempt"));
        assertEquals("Interrupted", activities.getJSONObject(2).getString("outcome"));
        assertEquals(0.0, activities.getJSONObject(2).getDouble("score"), 0.0);
    }

    @Test
    void aLongSessionDropsTheOldestEventsToStayUnder24Kb() throws Exception {
        SessionReport report = new SessionReport("0.2.0", "PP1", 1);
        int rounds = 90; // 30 minutes of 20-second rounds
        for (int r = 0; r < rounds; r++) {
            Round round = new Round(LESSON, r * 20_000L, 20_000, 5);
            SessionReport.Activity activity = report.startActivity(LESSON.id, r * 20_000L);
            for (int i = 0; i < 12; i++) {
                activity.tap(i * 1_500, "answer" + (i % 3));
                activity.evaluation(i * 1_500 + 5, "count 6 mango", "6", i % 2 == 0);
                round.answer(i % 2 == 0, r * 20_000L + i * 1_500);
            }
            activity.finish(Round.Outcome.NotPassed, round, 20_000);
        }

        String text = report.toJson(1, 0);
        assertTrue(ContentSessionLimits.utf8SizeInBytes(text) < SessionReport.TARGET_MAX_BYTES);
        JSONObject json = new JSONObject(text);
        assertTrue(json.getBoolean("eventsTruncated"));
        JSONArray activities = json.getJSONArray("activities");
        assertEquals(rounds, activities.length(), "every round's summary is kept");
        assertFalse(activities.getJSONObject(0).has("events"), "the oldest round lost its events");
        assertTrue(activities.getJSONObject(rounds - 1).has("events"), "the newest kept them");
        boolean withEvents = false;
        for (int i = 0; i < rounds; i++) {
            if (activities.getJSONObject(i).has("events")) withEvents = true;
            else assertFalse(withEvents, "only the oldest rounds lose their events");
        }
    }

    @Test
    void evenAnExtremeSessionStaysUnderTheLimit() {
        SessionReport report = new SessionReport("0.2.0", "PP1", 1);
        for (int r = 0; r < 200; r++) report.startActivity(LESSON.id, r);
        String text = report.toJson(1, 0);
        assertTrue(ContentSessionLimits.utf8SizeInBytes(text) < SessionReport.TARGET_MAX_BYTES);
        assertTrue(text.contains("activitiesDropped"));
    }
}
