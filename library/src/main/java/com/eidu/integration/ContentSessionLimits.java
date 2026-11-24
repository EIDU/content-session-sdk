package com.eidu.integration;

import androidx.annotation.NonNull;
import java.nio.charset.StandardCharsets;

/**
 * The size limits of a content session launch and its result.
 *
 * <p>Sizes are measured in bytes of the value's UTF-8 encoding, as {@link #utf8SizeInBytes} returns
 * them.
 */
public final class ContentSessionLimits {

    /** The largest progress record an app may return, in UTF-8 bytes. */
    public static final int MAX_PROGRESS_RECORD_BYTES = 2_048;

    /** The most progress records a launch passes to the app. */
    public static final int MAX_PROGRESS_RECORDS = 50;

    /** The largest {@link RunContentSessionResult#additionalData}, in UTF-8 bytes. */
    public static final int MAX_ADDITIONAL_DATA_BYTES = 32_768;

    /**
     * The largest {@link RunContentSessionResult#errorDetails}, in UTF-8 bytes. Longer error
     * details are shortened rather than rejected.
     */
    public static final int MAX_ERROR_DETAILS_BYTES = 32_768;

    private ContentSessionLimits() {}

    /**
     * Returns the size of a value as the limits measure it.
     *
     * @param value The value to measure.
     * @return The number of bytes in the value's UTF-8 encoding.
     */
    public static int utf8SizeInBytes(@NonNull String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }

    /**
     * Shortens a value to at most {@code maxBytes} UTF-8 bytes without splitting a character.
     *
     * @param value The value to shorten.
     * @param maxBytes The largest allowed size in UTF-8 bytes.
     * @return The value itself if it fits, otherwise its longest prefix that fits.
     */
    @NonNull
    static String truncateToUtf8Bytes(@NonNull String value, int maxBytes) {
        if (utf8SizeInBytes(value) <= maxBytes) return value;
        int bytes = 0;
        int end = 0;
        while (end < value.length()) {
            int codePoint = value.codePointAt(end);
            int size = utf8Size(codePoint);
            if (bytes + size > maxBytes) break;
            bytes += size;
            end += Character.charCount(codePoint);
        }
        return value.substring(0, end);
    }

    private static int utf8Size(int codePoint) {
        if (codePoint < 0x80) return 1;
        if (codePoint < 0x800) return 2;
        if (codePoint < 0x10000) return 3;
        return 4;
    }
}
