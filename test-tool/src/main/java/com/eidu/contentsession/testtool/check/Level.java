package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;

/** How serious a finding is, in the words the test tool shows to developers. */
public enum Level {
    /** The school app can't launch the app, or would change or drop part of the result. */
    Error("Error"),
    /** The school app keeps the result as received, but the app breaks a rule of the spec. */
    Warning("Warning"),
    /** Within the limits, but close. */
    NearLimit("Near limit");

    /** The label shown in the app. */
    @NonNull public final String label;

    Level(@NonNull String label) {
        this.label = label;
    }
}
