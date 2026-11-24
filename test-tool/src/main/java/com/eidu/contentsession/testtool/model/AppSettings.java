package com.eidu.contentsession.testtool.model;

import androidx.annotation.Nullable;

/** The launch settings the App screen keeps for one app. */
public final class AppSettings {
    public static final long DEFAULT_REMAINING_MS = 30 * 60_000L;
    public static final long DEFAULT_INACTIVITY_MS = 2 * 60_000L;

    @Nullable public String learnerId;
    @Nullable public String deviceName;

    /** The grade to send, or null for none. */
    @Nullable public String grade = "Grade1";

    public long remainingMs = DEFAULT_REMAINING_MS;
    public long inactivityMs = DEFAULT_INACTIVITY_MS;
}
