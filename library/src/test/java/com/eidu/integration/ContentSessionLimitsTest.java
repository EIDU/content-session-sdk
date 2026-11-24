package com.eidu.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class ContentSessionLimitsTest {

    @Test
    void limitsMatchTheSpec() {
        // These are the limits on the provider spec page. Change them only together with it.
        assertEquals(2_048, ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES);
        assertEquals(50, ContentSessionLimits.MAX_PROGRESS_RECORDS);
        assertEquals(32_768, ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES);
        assertEquals(32_768, ContentSessionLimits.MAX_ERROR_DETAILS_BYTES);
    }

    @Test
    void measuresUtf8Bytes() {
        assertEquals(0, ContentSessionLimits.utf8SizeInBytes(""));
        assertEquals(3, ContentSessionLimits.utf8SizeInBytes("abc"));
        assertEquals(2, ContentSessionLimits.utf8SizeInBytes("é"));
        assertEquals(3, ContentSessionLimits.utf8SizeInBytes("€"));
        assertEquals(4, ContentSessionLimits.utf8SizeInBytes("😀"));
    }

    @Test
    void keepsAValueThatFits() {
        String value = "abc";
        assertSame(value, ContentSessionLimits.truncateToUtf8Bytes(value, 3));
    }

    @Test
    void shortensToTheLimit() {
        assertEquals("ab", ContentSessionLimits.truncateToUtf8Bytes("abc", 2));
    }

    @Test
    void neverSplitsAMultiByteCharacter() {
        // "a€" is 1 + 3 bytes; 3 bytes only fit the "a".
        assertEquals("a", ContentSessionLimits.truncateToUtf8Bytes("a€b", 3));
        assertEquals("a€", ContentSessionLimits.truncateToUtf8Bytes("a€b", 4));
    }

    @Test
    void neverSplitsASurrogatePair() {
        // The emoji is two Java chars and 4 UTF-8 bytes.
        assertEquals("a", ContentSessionLimits.truncateToUtf8Bytes("a😀", 4));
        assertEquals("a😀", ContentSessionLimits.truncateToUtf8Bytes("a😀b", 5));
    }
}
