package com.eidu.contentsession.testtool;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Evaluation;
import com.eidu.contentsession.testtool.check.ManifestChecks;
import com.eidu.contentsession.testtool.check.ManifestFacts;
import com.eidu.contentsession.testtool.fake.FakeSessionActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Reads real manifest facts from the package manager, using the debug build's fake app. */
@RunWith(AndroidJUnit4.class)
public class ManifestFactsTest {

    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void readsTheFakeSessionActivity() {
        ManifestFacts facts =
                SessionApps.facts(context.getPackageManager(), context.getPackageName());

        assertNotNull(facts);
        assertEquals(1, facts.sessionActivities.size());
        ManifestFacts.SessionActivity activity = facts.sessionActivities.get(0);
        assertEquals(FakeSessionActivity.class.getName(), activity.className);
        assertFalse(activity.exported);
        assertEquals(ManifestFacts.LAUNCH_MULTIPLE, activity.launchMode);
        assertEquals(context.getPackageName(), activity.taskAffinity);
        assertTrue(facts.requestedPermissions.contains("android.permission.QUERY_ALL_PACKAGES"));
        assertTrue(facts.dangerousPermissions.isEmpty());
    }

    @Test
    public void checksFlagTheFakeActivityAsNotExported() {
        ManifestFacts facts =
                SessionApps.facts(context.getPackageManager(), context.getPackageName());
        assertNotNull(facts);

        Evaluation evaluation = ManifestChecks.check(facts);

        assertEquals(evaluation.findings.toString(), 1, evaluation.findings.size());
        assertEquals(Check.SESSION_ACTIVITY_EXPORTED, evaluation.findings.get(0).check);
        assertTrue(evaluation.passed.contains(Check.SESSION_ACTIVITY_COUNT));
        assertTrue(evaluation.passed.contains(Check.STANDARD_LAUNCH_MODE));
        assertTrue(evaluation.passed.contains(Check.NO_RUNTIME_PERMISSIONS));
    }

    @Test
    public void uninstalledPackageHasNoFacts() {
        assertNull(SessionApps.facts(context.getPackageManager(), "com.example.not.installed"));
    }

    @Test
    public void homeLeavesOutTheTestToolItself() {
        for (SessionApps.App app : SessionApps.find(context))
            assertFalse(context.getPackageName().equals(app.packageName));
    }
}
