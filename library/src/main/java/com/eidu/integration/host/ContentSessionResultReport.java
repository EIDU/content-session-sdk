package com.eidu.integration.host;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.integration.RunContentSessionResult;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What {@link ContentSessionResultReader} made of a result: what to keep, and what was wrong. */
public final class ContentSessionResultReport {

    /**
     * The result to keep. Never null: when the app returned nothing usable, this is an {@code
     * Error} result with the time from launch to result as its foreground duration. Its {@link
     * RunContentSessionResult#version} is this library's version, see {@link #resultVersion} for
     * the app's.
     */
    @NonNull public final RunContentSessionResult result;

    /** The contract version the app's result declared, or null if it was missing or not an int. */
    @Nullable public final Integer resultVersion;

    /**
     * The outcome exactly as the app returned it, or null if it was missing or not a String. Keeps
     * outcomes from a newer contract version, which {@link #result} records as {@code Error}.
     */
    @Nullable public final String outcomeAsReceived;

    /** Every problem found, in the order the reader checks them. Unmodifiable. */
    @NonNull public final List<ContentSessionProblem> problems;

    ContentSessionResultReport(
            @NonNull RunContentSessionResult result,
            @Nullable Integer resultVersion,
            @Nullable String outcomeAsReceived,
            @NonNull List<ContentSessionProblem> problems) {
        this.result = result;
        this.resultVersion = resultVersion;
        this.outcomeAsReceived = outcomeAsReceived;
        this.problems = Collections.unmodifiableList(new ArrayList<>(problems));
    }

    /**
     * Returns whether the reader had to replace or drop part of the result.
     *
     * @return True if any problem has {@link ContentSessionProblem.Severity#Error}.
     */
    public boolean hasErrors() {
        for (ContentSessionProblem problem : problems)
            if (problem.severity == ContentSessionProblem.Severity.Error) return true;
        return false;
    }

    @NonNull
    @Override
    public String toString() {
        return "ContentSessionResultReport{result="
                + result
                + ", resultVersion="
                + resultVersion
                + ", outcomeAsReceived="
                + outcomeAsReceived
                + ", problems="
                + problems
                + "}";
    }
}
