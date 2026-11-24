package com.eidu.contentsession.testtool.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ManifestChecksTest {

    private static final String PACKAGE = "com.example.app";

    private static ManifestFacts.SessionActivity activity(
            String name, boolean exported, int launchMode, String taskAffinity) {
        return new ManifestFacts.SessionActivity(
                PACKAGE + name, exported, launchMode, taskAffinity);
    }

    private static ManifestFacts.SessionActivity good() {
        return activity(".SessionActivity", true, ManifestFacts.LAUNCH_MULTIPLE, PACKAGE);
    }

    private static Evaluation check(
            List<ManifestFacts.SessionActivity> activities,
            List<String> requested,
            List<String> dangerous) {
        return ManifestChecks.check(new ManifestFacts(PACKAGE, activities, requested, dangerous));
    }

    @Test
    void correctEntryHasNoFindingsAndPassesEveryManifestCheck() {
        Evaluation evaluation =
                check(
                        Collections.singletonList(good()),
                        Collections.singletonList("android.permission.VIBRATE"),
                        Collections.emptyList());

        assertTrue(evaluation.findings.isEmpty(), evaluation.findings.toString());
        assertEquals(
                Arrays.asList(
                        Check.SESSION_ACTIVITY_COUNT,
                        Check.SESSION_ACTIVITY_EXPORTED,
                        Check.STANDARD_LAUNCH_MODE,
                        Check.NO_RUNTIME_PERMISSIONS,
                        Check.NO_NETWORK_OR_NOTIFICATION_PERMISSIONS),
                evaluation.passed);
    }

    @Test
    void noSessionActivityIsAnError() {
        Evaluation evaluation =
                check(Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        assertEquals(1, evaluation.findings.size());
        assertEquals(Check.SESSION_ACTIVITY_COUNT, evaluation.findings.get(0).check);
        assertEquals(Level.Error, evaluation.findings.get(0).level);
        assertFalse(evaluation.passed.contains(Check.SESSION_ACTIVITY_EXPORTED));
    }

    @Test
    void twoSessionActivitiesAreAnError() {
        Evaluation evaluation =
                check(
                        Arrays.asList(good(), activity(".Other", true, 0, PACKAGE)),
                        Collections.emptyList(),
                        Collections.emptyList());

        assertTrue(evaluation.has(Check.SESSION_ACTIVITY_COUNT));
        assertTrue(evaluation.findings.get(0).message.contains(".SessionActivity"));
        assertTrue(evaluation.findings.get(0).message.contains(".Other"));
    }

    @Test
    void notExportedIsAnError() {
        Evaluation evaluation =
                check(
                        Collections.singletonList(activity(".SessionActivity", false, 0, PACKAGE)),
                        Collections.emptyList(),
                        Collections.emptyList());

        assertTrue(evaluation.has(Check.SESSION_ACTIVITY_EXPORTED));
        assertTrue(evaluation.has(Level.Error));
    }

    @Test
    void singleTaskIsAnError() {
        Evaluation evaluation =
                check(
                        Collections.singletonList(activity(".SessionActivity", true, 2, PACKAGE)),
                        Collections.emptyList(),
                        Collections.emptyList());

        assertTrue(evaluation.has(Check.STANDARD_LAUNCH_MODE));
        assertTrue(evaluation.findings.get(0).message.contains("singleTask"));
    }

    @Test
    void ownOrEmptyTaskAffinityIsAnError() {
        assertTrue(
                check(
                                Collections.singletonList(
                                        activity(".SessionActivity", true, 0, "com.other")),
                                Collections.emptyList(),
                                Collections.emptyList())
                        .has(Check.STANDARD_LAUNCH_MODE));
        assertTrue(
                check(
                                Collections.singletonList(
                                        activity(".SessionActivity", true, 0, null)),
                                Collections.emptyList(),
                                Collections.emptyList())
                        .has(Check.STANDARD_LAUNCH_MODE));
    }

    @Test
    void dangerousPermissionsAreAWarning() {
        Evaluation evaluation =
                check(
                        Collections.singletonList(good()),
                        Collections.singletonList("android.permission.CAMERA"),
                        Collections.singletonList("android.permission.CAMERA"));

        assertEquals(1, evaluation.findings.size());
        assertEquals(Check.NO_RUNTIME_PERMISSIONS, evaluation.findings.get(0).check);
        assertEquals(Level.Warning, evaluation.findings.get(0).level);
        assertTrue(evaluation.findings.get(0).message.contains("CAMERA"));
    }

    @Test
    void internetAndNotificationsAreAWarning() {
        Evaluation evaluation =
                check(
                        Collections.singletonList(good()),
                        Arrays.asList(ManifestChecks.INTERNET, ManifestChecks.POST_NOTIFICATIONS),
                        Collections.emptyList());

        assertEquals(1, evaluation.findings.size());
        assertEquals(
                Check.NO_NETWORK_OR_NOTIFICATION_PERMISSIONS, evaluation.findings.get(0).check);
        assertTrue(evaluation.findings.get(0).message.contains("INTERNET and POST_NOTIFICATIONS"));
    }
}
