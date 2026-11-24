package com.eidu.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import android.content.Intent;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RunContentSessionResultIntentTest {

    private static final RunContentSessionResult FULL =
            RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 1_795_000)
                    .withAdditionalData("{\"activities\":[]}")
                    .withErrorDetails("none")
                    .withProgressRecord("{\"v\":1}");

    private static String ofSize(int bytes) {
        StringBuilder builder = new StringBuilder(bytes);
        for (int i = 0; i < bytes; i++) builder.append('x');
        return builder.toString();
    }

    @Test
    public void roundTripsAFullResult() {
        assertEquals(FULL, RunContentSessionResult.fromIntent(FULL.toIntent()));
    }

    @Test
    public void roundTripsAMinimalResult() {
        RunContentSessionResult minimal =
                RunContentSessionResult.of(ContentSessionOutcome.Abort, 0);
        assertEquals(minimal, RunContentSessionResult.fromIntent(minimal.toIntent()));
    }

    @Test
    public void writesTheExtrasTheSpecNames() {
        Bundle extras = FULL.toIntent().getExtras();
        assertEquals(1, extras.getInt("version"));
        assertEquals("TimeUp", extras.getString("contentSessionOutcome"));
        assertEquals(1_795_000L, extras.getLong("foregroundDurationInMs"));
        assertEquals("{\"activities\":[]}", extras.getString("additionalData"));
        assertEquals("none", extras.getString("errorDetails"));
        assertEquals("{\"v\":1}", extras.getString("progressRecord"));
    }

    @Test
    public void leavesOutOptionalValuesThatAreNull() {
        Intent intent = RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 0).toIntent();
        assertFalse(intent.hasExtra("additionalData"));
        assertFalse(intent.hasExtra("errorDetails"));
        assertFalse(intent.hasExtra("progressRecord"));
    }

    @Test
    public void strictReadingRejectsBrokenResults() {
        assertRejected(FULL.toIntent().putExtra("contentSessionOutcome", "Success"));
        assertRejected(FULL.toIntent().putExtra("contentSessionOutcome", 1));
        assertRejected(FULL.toIntent().putExtra("foregroundDurationInMs", 5));
        assertRejected(FULL.toIntent().putExtra("foregroundDurationInMs", -1L));
        assertRejected(FULL.toIntent().putExtra("version", "1"));
        assertRejected(FULL.toIntent().putExtra("progressRecord", 1));
        assertRejected(
                FULL.toIntent()
                        .putExtra(
                                "progressRecord",
                                ofSize(ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES + 1)));
        assertRejected(
                FULL.toIntent()
                        .putExtra(
                                "additionalData",
                                ofSize(ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES + 1)));
        assertRejected(
                FULL.toIntent()
                        .putExtra(
                                "errorDetails",
                                ofSize(ContentSessionLimits.MAX_ERROR_DETAILS_BYTES + 1)));

        for (String extra :
                new String[] {"version", "contentSessionOutcome", "foregroundDurationInMs"}) {
            Intent intent = FULL.toIntent();
            intent.removeExtra(extra);
            assertRejected(intent);
        }
    }

    @Test
    public void strictReadingKeepsTheAppsVersion() {
        assertEquals(
                3,
                RunContentSessionResult.fromIntent(FULL.toIntent().putExtra("version", 3)).version);
    }

    private static void assertRejected(Intent intent) {
        assertThrows(
                IllegalArgumentException.class, () -> RunContentSessionResult.fromIntent(intent));
    }
}
