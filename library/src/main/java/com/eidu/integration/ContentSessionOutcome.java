package com.eidu.integration;

import androidx.annotation.Nullable;

/** How a content session ended. Apps return one of these in {@link RunContentSessionResult}. */
public enum ContentSessionOutcome {
    /**
     * The learner used up {@link RunContentSessionRequest#remainingForegroundTimeInMs} of
     * foreground time.
     */
    TimeUp,

    /**
     * The app was in the foreground for {@link RunContentSessionRequest#inactivityTimeoutInMs}
     * without any touch.
     */
    TimeoutInactivity,

    /** The learner left early, through the app's exit control or the system back button. */
    Abort,

    /**
     * The app has nothing more to offer this learner right now. Optional: apps that always have
     * content never use it.
     */
    ContentComplete,

    /**
     * A technical problem kept the learner from starting or continuing. Set {@link
     * RunContentSessionResult#errorDetails} as well.
     */
    Error;

    /**
     * Looks up an outcome by its name.
     *
     * @param name The outcome's name, as it travels in the result intent.
     * @return The outcome, or null if the name is null or not an outcome this version knows.
     */
    @Nullable
    public static ContentSessionOutcome fromName(@Nullable String name) {
        if (name == null) return null;
        for (ContentSessionOutcome outcome : values())
            if (outcome.name().equals(name)) return outcome;
        return null;
    }
}
