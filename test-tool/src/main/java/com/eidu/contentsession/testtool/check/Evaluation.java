package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** The findings of a set of checks, and the checks that ran without a finding. */
public final class Evaluation {

    /** Every finding, Errors first, then Warnings, then Near-limit notes. Unmodifiable. */
    @NonNull public final List<Finding> findings;

    /** The checks that ran and found nothing, in the order of {@link Check}. Unmodifiable. */
    @NonNull public final List<Check> passed;

    public Evaluation(@NonNull List<Finding> findings, @NonNull List<Check> passed) {
        List<Finding> sorted = new ArrayList<>(findings);
        Collections.sort(sorted, (a, b) -> a.level.compareTo(b.level));
        this.findings = Collections.unmodifiableList(sorted);
        this.passed = Collections.unmodifiableList(new ArrayList<>(passed));
    }

    /** Whether any finding is at {@code level}. */
    public boolean has(@NonNull Level level) {
        for (Finding finding : findings) if (finding.level == level) return true;
        return false;
    }

    /** Whether any finding comes from {@code check}. */
    public boolean has(@NonNull Check check) {
        for (Finding finding : findings) if (finding.check == check) return true;
        return false;
    }

    /** Collects findings and the checks that ran. */
    public static final class Builder {
        private final List<Finding> findings = new ArrayList<>();
        private final Set<Check> ran = EnumSet.noneOf(Check.class);

        /** Marks {@code check} as run, whether or not it finds something. */
        @NonNull
        public Builder ran(@NonNull Check check) {
            ran.add(check);
            return this;
        }

        /** Adds a finding; its check counts as run. */
        @NonNull
        public Builder add(@NonNull Finding finding) {
            ran.add(finding.check);
            findings.add(finding);
            return this;
        }

        @NonNull
        public Builder addAll(@NonNull Evaluation other) {
            findings.addAll(other.findings);
            ran.addAll(other.passed);
            for (Finding finding : other.findings) ran.add(finding.check);
            return this;
        }

        @NonNull
        public Evaluation build() {
            Set<Check> failed = EnumSet.noneOf(Check.class);
            for (Finding finding : findings) failed.add(finding.check);
            List<Check> passed = new ArrayList<>();
            for (Check check : ran) if (!failed.contains(check)) passed.add(check);
            return new Evaluation(findings, passed);
        }
    }
}
