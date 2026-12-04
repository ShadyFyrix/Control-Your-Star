package com.lvs.controlyourstar;

import com.lvs.controlyourstar.bridge.TssBridge;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TssProtocolLabelTest {
    @Test
    void extractsShortProtocolCodesAcrossTitleAndIdFormats() {
        assertEquals("SS-05", TssBridge.formatShortProtocolLabel("tesseract", "SS-05 · Tesseract", "The Shooting Star", 4));
        assertEquals("SS-01", TssBridge.formatShortProtocolLabel("ss01_rail", "The Shooting Star: SS-1 Orbital Rail", "The Shooting Star", 0));
        assertEquals("SS-06", TssBridge.formatShortProtocolLabel("ss_06", "Gravitia", "The Shooting Star", 5));
        assertEquals("SS-03", TssBridge.formatShortProtocolLabel("unknown", "Beam", "The Shooting Star", 2));
    }

    @Test
    void parsesTssStopSummaryCounts() {
        assertEquals(0, TssBridge.parseTssStopCount(null));
        assertEquals(0, TssBridge.parseTssStopCount("   "));
        assertEquals(0, TssBridge.parseTssStopCount("No active strikes"));
        assertEquals(1, TssBridge.parseTssStopCount("Stopped 1 strike"));
        assertEquals(3, TssBridge.parseTssStopCount("Stopped 1 strike and 2 effects"));
    }
}
