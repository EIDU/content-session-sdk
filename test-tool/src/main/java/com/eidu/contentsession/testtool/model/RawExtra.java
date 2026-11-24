package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;

/** One extra of a result intent exactly as the app returned it, for the result screen. */
public final class RawExtra {
    /** The value's Java type, for example "String", "Integer" or "Long". */
    @NonNull public final String type;

    /** The value as text, shortened if very long. */
    @NonNull public final String text;

    /** The UTF-8 size of a String value, or -1 for other types. */
    public final int utf8Bytes;

    public RawExtra(@NonNull String type, @NonNull String text, int utf8Bytes) {
        this.type = type;
        this.text = text;
        this.utf8Bytes = utf8Bytes;
    }
}
