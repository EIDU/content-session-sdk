package com.eidu.integration.host;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.pm.ActivityInfo;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ContentSessionActivitiesTest {

    private final Context context = InstrumentationRegistry.getInstrumentation().getContext();

    @Test
    public void findsTheSessionActivityOfAnInstalledPackage() {
        List<ActivityInfo> activities =
                ContentSessionActivities.find(
                        context.getPackageManager(), context.getPackageName());
        assertEquals(1, activities.size());
        assertEquals(FakeSessionActivity.class.getName(), activities.get(0).name);
    }

    @Test
    public void findsNothingForAPackageThatIsntInstalled() {
        assertTrue(
                ContentSessionActivities.find(
                                context.getPackageManager(), "com.example.not.installed")
                        .isEmpty());
    }
}
