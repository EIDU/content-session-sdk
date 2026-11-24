package com.eidu.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.os.Bundle;
import android.os.Parcel;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RunContentSessionRequestIntentTest {

    private static final RunContentSessionRequest REQUEST =
            RunContentSessionRequest.of(
                    "4f6a1c2e-7b1d-4c55-9d1f-0a8e2b3c4d5e",
                    1_800_000,
                    120_000,
                    LearningScopes.of("Grade2"),
                    Arrays.asList(
                            "{\"v\":1,\"readBooks\":\"0101\"}",
                            "{\"v\":1,\"readBooks\":\"0111\"}"));

    private static Intent validIntent() {
        return REQUEST.toIntent("com.example.app", "com.example.app.SessionActivity");
    }

    @Test
    public void roundTripsThroughAnIntent() {
        assertEquals(REQUEST, RunContentSessionRequest.fromIntent(validIntent()));
    }

    @Test
    public void roundTripsThroughAParcel() {
        Parcel parcel = Parcel.obtain();
        try {
            validIntent().writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            Intent read = Intent.CREATOR.createFromParcel(parcel);
            assertEquals(REQUEST, RunContentSessionRequest.fromIntent(read));
        } finally {
            parcel.recycle();
        }
    }

    @Test
    public void toIntentTargetsTheGivenActivityWithTheSessionAction() {
        Intent intent = validIntent();
        assertEquals(RunContentSessionRequest.ACTION, intent.getAction());
        assertEquals("com.example.app", intent.getComponent().getPackageName());
        assertEquals("com.example.app.SessionActivity", intent.getComponent().getClassName());
    }

    @Test
    public void writesTheExtrasTheSpecNames() {
        Bundle extras = validIntent().getExtras();
        assertEquals(1, extras.getInt("version"));
        assertEquals(REQUEST.contentSessionId, extras.getString("contentSessionId"));
        assertEquals(1_800_000L, extras.getLong("remainingForegroundTimeInMs"));
        assertEquals(120_000L, extras.getLong("inactivityTimeoutInMs"));
        assertEquals("Grade2", extras.getBundle("learningScopes").getString("grade"));
        assertEquals(2, extras.getStringArray("progressRecords").length);
    }

    @Test
    public void returnsNullForAnotherAction() {
        Intent intent = validIntent().setAction("com.eidu.integration.LAUNCH_LEARNING_UNIT");
        assertNull(RunContentSessionRequest.fromIntent(intent));
    }

    @Test
    public void rejectsEachMissingRequiredExtra() {
        for (String extra :
                new String[] {
                    "version",
                    "contentSessionId",
                    "remainingForegroundTimeInMs",
                    "inactivityTimeoutInMs",
                    "learningScopes",
                    "progressRecords"
                }) {
            Intent intent = validIntent();
            intent.removeExtra(extra);
            assertThrows(
                    extra,
                    IllegalArgumentException.class,
                    () -> RunContentSessionRequest.fromIntent(intent));
        }
    }

    @Test
    public void rejectsExtrasOfTheWrongType() {
        Intent intTime = validIntent().putExtra("remainingForegroundTimeInMs", 1_800_000);
        assertThrows(
                IllegalArgumentException.class, () -> RunContentSessionRequest.fromIntent(intTime));

        Intent listRecords =
                validIntent()
                        .putStringArrayListExtra(
                                "progressRecords", new ArrayList<>(Collections.singletonList("x")));
        assertThrows(
                IllegalArgumentException.class,
                () -> RunContentSessionRequest.fromIntent(listRecords));

        Intent stringVersion = validIntent().putExtra("version", "1");
        assertThrows(
                IllegalArgumentException.class,
                () -> RunContentSessionRequest.fromIntent(stringVersion));
    }

    @Test
    public void rejectsANullProgressRecord() {
        Intent intent = validIntent().putExtra("progressRecords", new String[] {"a", null});
        assertThrows(
                IllegalArgumentException.class, () -> RunContentSessionRequest.fromIntent(intent));
    }

    @Test
    public void acceptsEmptyScopesAndRecords() {
        Intent intent =
                validIntent()
                        .putExtra("learningScopes", new Bundle())
                        .putExtra("progressRecords", new String[0]);
        RunContentSessionRequest request = RunContentSessionRequest.fromIntent(intent);
        assertNull(request.learningScopes.grade);
        assertTrue(request.progressRecords.isEmpty());
    }

    @Test
    public void acceptsANewerVersionAndIgnoresUnknownValues() {
        Bundle scopes = new Bundle();
        scopes.putString("grade", "Grade1");
        scopes.putString("subject", "literacy");
        Intent intent =
                validIntent()
                        .putExtra("version", 7)
                        .putExtra("learningScopes", scopes)
                        .putExtra("somethingNew", true);

        RunContentSessionRequest request = RunContentSessionRequest.fromIntent(intent);
        assertEquals(7, request.version);
        assertEquals(LearningScopes.of("Grade1"), request.learningScopes);
    }

    @Test
    public void ignoresAGradeThatIsntAString() {
        Bundle scopes = new Bundle();
        scopes.putInt("grade", 2);
        Intent intent = validIntent().putExtra("learningScopes", scopes);
        assertNull(RunContentSessionRequest.fromIntent(intent).learningScopes.grade);
    }

    /**
     * The largest request the library lets a host build must stay well below Android's 1 MB
     * transaction buffer, which is shared with everything else the process sends at that moment.
     */
    @Test
    public void largestAllowedRequestStaysUnder300KbWhenParcelled() {
        StringBuilder record = new StringBuilder();
        for (int i = 0; i < ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES; i++) record.append('x');
        List<String> records = new ArrayList<>();
        for (int i = 0; i < ContentSessionLimits.MAX_PROGRESS_RECORDS; i++)
            records.add(record.toString());
        Intent intent =
                RunContentSessionRequest.of(
                                "4f6a1c2e-7b1d-4c55-9d1f-0a8e2b3c4d5e",
                                1_800_000,
                                120_000,
                                LearningScopes.of("Grade12"),
                                records)
                        .toIntent("com.example.app", "com.example.app.SessionActivity");

        Parcel parcel = Parcel.obtain();
        try {
            intent.writeToParcel(parcel, 0);
            int size = parcel.dataSize();
            assertTrue("Parcelled request is " + size + " bytes", size < 300 * 1024);
        } finally {
            parcel.recycle();
        }
    }
}
