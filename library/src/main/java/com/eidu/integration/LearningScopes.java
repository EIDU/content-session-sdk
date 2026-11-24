package com.eidu.integration;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.Objects;

/**
 * What the app should offer the learner in a content session.
 *
 * <p>Version 1 of the contract defines one scope, {@link #grade}. Later versions may add more, such
 * as a subject. Apps ignore scopes they don't know, and choose a sensible default when a scope is
 * missing.
 */
public final class LearningScopes {

    /** The key of {@link #grade} in the {@code learningScopes} bundle. */
    public static final String GRADE = "grade";

    /**
     * The grade of the learner's class, for example {@code "Grade1"}. One of {@code PP1}, {@code
     * PP2}, {@code Grade1} … {@code Grade12}, or null if the school app didn't pass a grade. The
     * library passes the value through without checking it.
     */
    @Nullable public final String grade;

    private LearningScopes(@Nullable String grade) {
        this.grade = grade;
    }

    /**
     * Creates learning scopes.
     *
     * @param grade <i>Optional</i>, see {@link #grade}.
     * @return The new instance.
     */
    @NonNull
    public static LearningScopes of(@Nullable String grade) {
        return new LearningScopes(grade);
    }

    /**
     * Reads learning scopes from the {@code learningScopes} bundle of a launch intent. Keys this
     * version doesn't know, and values that aren't strings, are ignored.
     *
     * @param bundle The bundle to read.
     * @return The learning scopes in the bundle.
     */
    @NonNull
    public static LearningScopes fromBundle(@NonNull Bundle bundle) {
        Object grade = BundleValues.get(bundle, GRADE);
        return new LearningScopes(grade instanceof String ? (String) grade : null);
    }

    /**
     * Writes these learning scopes to a bundle, leaving out scopes that are null.
     *
     * @return A new bundle with one string per scope.
     */
    @NonNull
    public Bundle toBundle() {
        Bundle bundle = new Bundle();
        if (grade != null) bundle.putString(GRADE, grade);
        return bundle;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LearningScopes that = (LearningScopes) o;
        return Objects.equals(grade, that.grade);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(grade);
    }

    @NonNull
    @Override
    public String toString() {
        return "LearningScopes{grade=" + grade + "}";
    }
}
