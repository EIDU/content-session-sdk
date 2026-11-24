package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import java.util.Locale;

/** Formats sizes and times the same way everywhere in the test tool. */
public final class Format {

    private Format() {}

    /** For example "1,610 of 2,048 bytes". */
    @NonNull
    public static String bytes(int size, int limit) {
        return String.format(Locale.ROOT, "%,d of %,d bytes", size, limit);
    }

    /** For example "1,610 bytes". */
    @NonNull
    public static String bytes(int size) {
        return String.format(Locale.ROOT, "%,d bytes", size);
    }

    /** For example "850 ms", "12.4 s", "1 min 5 s" or "30 min". */
    @NonNull
    public static String duration(long ms) {
        if (ms < 0) return "-" + duration(-ms);
        if (ms < 1_000) return ms + " ms";
        if (ms < 60_000) {
            String text = String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
            return text.endsWith(".0 s") ? text.replace(".0 s", " s") : text;
        }
        long minutes = ms / 60_000;
        long seconds = (ms % 60_000) / 1_000;
        return seconds == 0 ? minutes + " min" : minutes + " min " + seconds + " s";
    }
}
