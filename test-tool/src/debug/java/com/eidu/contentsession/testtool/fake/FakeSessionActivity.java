package com.eidu.contentsession.testtool.fake;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;

/**
 * A session app for instrumented tests that returns the result named by {@link #EXTRA_CASE}. It
 * writes the raw intent extras itself, as an app without the library would, because the library's
 * builders refuse broken values.
 */
public class FakeSessionActivity extends Activity {

    public static final String EXTRA_CASE = "fakeCase";

    /** The results this activity can return. */
    public enum Case {
        CORRECT,
        NOT_RESULT_OK,
        NO_RESULT_INTENT,
        MISSING_OUTCOME,
        UNKNOWN_OUTCOME,
        INT_FOREGROUND_DURATION,
        FOREGROUND_OVER_WALL_CLOCK,
        ADDITIONAL_DATA_NOT_A_STRING,
        ADDITIONAL_DATA_TOO_LARGE,
        ADDITIONAL_DATA_NOT_JSON,
        ERROR_WITHOUT_DETAILS,
        PROGRESS_RECORD_TOO_LARGE,
        PROGRESS_RECORD_NEAR_LIMIT,
        ADDITIONAL_DATA_NEAR_LIMIT,
        TIME_UP_FAR_FROM_REMAINING
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Case fakeCase = Case.valueOf(getIntent().getStringExtra(EXTRA_CASE));
        if (fakeCase == Case.NOT_RESULT_OK) {
            setResult(RESULT_CANCELED);
        } else if (fakeCase == Case.NO_RESULT_INTENT) {
            setResult(RESULT_OK);
        } else {
            setResult(RESULT_OK, result(fakeCase));
        }
        finish();
    }

    @NonNull
    static Intent result(@NonNull Case fakeCase) {
        Intent result =
                new Intent()
                        .putExtra("version", 1)
                        .putExtra("contentSessionOutcome", "Abort")
                        .putExtra("foregroundDurationInMs", 1_000L)
                        .putExtra("additionalData", "{\"activities\":[]}")
                        .putExtra("progressRecord", "{\"v\":1,\"lesson\":2}");
        switch (fakeCase) {
            case MISSING_OUTCOME:
                result.removeExtra("contentSessionOutcome");
                break;
            case UNKNOWN_OUTCOME:
                result.putExtra("contentSessionOutcome", "Finished");
                break;
            case INT_FOREGROUND_DURATION:
                result.putExtra("foregroundDurationInMs", 1_000);
                break;
            case FOREGROUND_OVER_WALL_CLOCK:
                result.putExtra("foregroundDurationInMs", 10 * 60 * 60_000L);
                break;
            case ADDITIONAL_DATA_NOT_A_STRING:
                result.putExtra("additionalData", 5);
                break;
            case ADDITIONAL_DATA_TOO_LARGE:
                result.putExtra("additionalData", jsonOfSize(33_000));
                break;
            case ADDITIONAL_DATA_NOT_JSON:
                result.putExtra("additionalData", "read 3 books");
                break;
            case ERROR_WITHOUT_DETAILS:
                result.putExtra("contentSessionOutcome", "Error");
                break;
            case PROGRESS_RECORD_TOO_LARGE:
                result.putExtra("progressRecord", jsonOfSize(2_100));
                break;
            case PROGRESS_RECORD_NEAR_LIMIT:
                result.putExtra("progressRecord", jsonOfSize(1_536));
                break;
            case ADDITIONAL_DATA_NEAR_LIMIT:
                result.putExtra("additionalData", jsonOfSize(25_000));
                break;
            case TIME_UP_FAR_FROM_REMAINING:
                result.putExtra("contentSessionOutcome", "TimeUp");
                break;
            default:
                break;
        }
        return result;
    }

    /** A JSON object of exactly {@code size} bytes. */
    @NonNull
    static String jsonOfSize(int size) {
        StringBuilder json = new StringBuilder("{\"x\":\"");
        while (json.length() < size - 2) json.append('a');
        return json.append("\"}").toString();
    }
}
