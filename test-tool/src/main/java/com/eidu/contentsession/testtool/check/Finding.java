package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import java.util.Objects;

/** One problem a {@link Check} found, with a message for the developer. */
public final class Finding {

    @NonNull public final Check check;
    @NonNull public final Level level;
    @NonNull public final String message;

    public Finding(@NonNull Check check, @NonNull Level level, @NonNull String message) {
        this.check = check;
        this.level = level;
        this.message = message;
    }

    /** A finding at the check's own level. */
    @NonNull
    public static Finding of(@NonNull Check check, @NonNull String message) {
        return new Finding(check, check.level, message);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Finding)) return false;
        Finding that = (Finding) o;
        return check == that.check && level == that.level && message.equals(that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(check, level, message);
    }

    @NonNull
    @Override
    public String toString() {
        return level.label + " " + check + ": " + message;
    }
}
