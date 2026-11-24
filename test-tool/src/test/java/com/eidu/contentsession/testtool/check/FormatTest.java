package com.eidu.contentsession.testtool.check;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatTest {

    @Test
    void bytesAgainstALimit() {
        assertEquals("1,610 of 2,048 bytes", Format.bytes(1_610, 2_048));
        assertEquals("12 bytes", Format.bytes(12));
    }

    @Test
    void durations() {
        assertEquals("850 ms", Format.duration(850));
        assertEquals("12.4 s", Format.duration(12_400));
        assertEquals("30 s", Format.duration(30_000));
        assertEquals("1 min 5 s", Format.duration(65_000));
        assertEquals("30 min", Format.duration(30 * 60_000));
    }
}
