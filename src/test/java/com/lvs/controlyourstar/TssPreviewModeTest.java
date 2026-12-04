package com.lvs.controlyourstar;

import com.lvs.controlyourstar.bridge.TssPreviewMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TssPreviewModeTest {
    @Test
    void mapsAllSixSkillIdsAndFallbackCleanly() {
        assertEquals(TssPreviewMode.RAILGUN, TssPreviewMode.fromSkillId("the_shooting_star"));
        assertEquals(TssPreviewMode.MERIDIAN, TssPreviewMode.fromSkillId("meridian"));
        assertEquals(TssPreviewMode.GUNGNIR, TssPreviewMode.fromSkillId("GUNGNIR"));
        assertEquals(TssPreviewMode.SEVEN_STARS, TssPreviewMode.fromSkillId("seven_stars"));
        assertEquals(TssPreviewMode.TESSERACT, TssPreviewMode.fromSkillId("tesseract"));
        assertEquals(TssPreviewMode.GRAVITIA, TssPreviewMode.fromSkillId("gravitia"));
        assertEquals(TssPreviewMode.RAILGUN, TssPreviewMode.fromSkillId("unknown"));
        assertEquals(TssPreviewMode.RAILGUN, TssPreviewMode.fromSkillId(null));
    }

    @Test
    void shaderIdsSpanSemanticsAndBigDipperNodesMatchSpec() {
        assertEquals(0, TssPreviewMode.RAILGUN.shaderId());
        assertEquals(1, TssPreviewMode.MERIDIAN.shaderId());
        assertEquals(2, TssPreviewMode.GUNGNIR.shaderId());
        assertEquals(3, TssPreviewMode.SEVEN_STARS.shaderId());
        assertEquals(4, TssPreviewMode.TESSERACT.shaderId());
        assertEquals(5, TssPreviewMode.GRAVITIA.shaderId());

        assertFalse(TssPreviewMode.RAILGUN.spanIsDiameter());
        assertFalse(TssPreviewMode.MERIDIAN.spanIsDiameter());
        assertFalse(TssPreviewMode.GUNGNIR.spanIsDiameter());
        assertTrue(TssPreviewMode.SEVEN_STARS.spanIsDiameter());
        assertTrue(TssPreviewMode.TESSERACT.spanIsDiameter());

        assertEquals(7, TssPreviewMode.BIG_DIPPER_NODES.length);
        for (float[] node : TssPreviewMode.BIG_DIPPER_NODES) {
            assertEquals(2, node.length);
            assertTrue(Math.abs(node[0]) <= 0.5f);
            assertTrue(Math.abs(node[1]) <= 0.5f);
        }
    }
}
