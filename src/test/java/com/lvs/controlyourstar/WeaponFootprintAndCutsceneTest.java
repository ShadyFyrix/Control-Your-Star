package com.lvs.controlyourstar;

import com.lvs.controlyourstar.block.entity.OrbitalConsoleBlockEntity;
import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.client.render.LiveTacticalMapRenderer;
import com.lvs.controlyourstar.client.render.SatCamPipRenderer;
import com.lvs.controlyourstar.client.render.WeaponFootprintRenderer;
import com.lvs.controlyourstar.client.render.WeaponFootprintRenderer.FootprintKind;
import com.lvs.controlyourstar.cutscene.LaunchCutsceneManager;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponFootprintAndCutsceneTest {
    @BeforeAll
    static void initMinecraftBootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    @Test
    void allSixTssSkillsMapToDistinctWeaponFootprints() {
        EnumSet<FootprintKind> seen = EnumSet.noneOf(FootprintKind.class);
        seen.add(WeaponFootprintRenderer.classify("railgun", false));
        seen.add(WeaponFootprintRenderer.classify("meridian", false));
        seen.add(WeaponFootprintRenderer.classify("gungnir", false));
        seen.add(WeaponFootprintRenderer.classify("seven_stars", false));
        seen.add(WeaponFootprintRenderer.classify("tesseract", false));
        seen.add(WeaponFootprintRenderer.classify("gravitia", true));

        assertEquals(6, seen.size());
        assertEquals(FootprintKind.RAILGUN, WeaponFootprintRenderer.classify("ss_01_railgun", false));
        assertEquals(FootprintKind.MERIDIAN, WeaponFootprintRenderer.classify("meridian", false));
        assertEquals(FootprintKind.GUNGNIR, WeaponFootprintRenderer.classify("gungnir", false));
        assertEquals(FootprintKind.SEVEN_STARS, WeaponFootprintRenderer.classify("seven_stars", false));
        assertEquals(FootprintKind.TESSERACT, WeaponFootprintRenderer.classify("tesseract", false));
        assertEquals(FootprintKind.GRAVITIA, WeaponFootprintRenderer.classify("any_id", true));

        TssBridge.SkillMetadata areaSkill = new TssBridge.SkillMetadata(
                0, "railgun", "SS-01", "Railgun", 0x38BDF8, false, 60, 100,
                1.0f, 10.0f, 1.0f, true, 14.0f, false, "power", 5.0f,
                false, 1.0f, 1.0f, 1.0f, true, true, 0.25f, 4.0f, 1.0f, new float[]{20f, 100f}, false
        );
        assertEquals(areaSkill.estimateBlastRadius(3.0f), WeaponFootprintRenderer.previewRadius(areaSkill, 3.0f), 1e-4f);

        TssBridge.SkillMetadata gravSkill = new TssBridge.SkillMetadata(
                5, "gravitia", "SS-06", "Gravitia", 0xA855F7, false, 200, 200,
                1.0f, 4.0f, 1.0f, true, 0.0f, true, "power", 2.0f,
                false, 1.0f, 1.0f, 1.0f, true, true, 0.25f, 4.0f, 1.0f, new float[]{100f}, true
        );
        assertEquals(18.0f, WeaponFootprintRenderer.previewRadius(gravSkill, 3.0f), 1e-4f);
    }

    @Test
    void playerCloseupDetectorSkipsIntroPoseAndKeepsOrbitalShots() {
        Vec3 playerFeet = new Vec3(100.0, 64.0, -50.0);
        assertTrue(LaunchCutsceneManager.isPlayerCloseupPose(new Vec3(102.0, 66.0, -47.0), playerFeet));
        assertTrue(LaunchCutsceneManager.isPlayerCloseupPose(new Vec3(95.0, 70.0, -54.0), playerFeet));

        assertFalse(LaunchCutsceneManager.isPlayerCloseupPose(new Vec3(100.0, 140.0, -50.0), playerFeet));
        assertFalse(LaunchCutsceneManager.isPlayerCloseupPose(new Vec3(132.0, 82.0, -18.0), playerFeet));
        assertFalse(LaunchCutsceneManager.isPlayerCloseupPose(null, playerFeet));
    }

    @Test
    void satCamPipClampsZoomBelowCloudLayerAndStaysAboveTerrain() {
        assertEquals(SatCamPipRenderer.MIN_ZOOM, SatCamPipRenderer.clampZoom(0.10f), 1e-5f);
        assertEquals(SatCamPipRenderer.MAX_ZOOM, SatCamPipRenderer.clampZoom(6.00f), 1e-5f);

        double farCamY = SatCamPipRenderer.computeSafeCamY(68, SatCamPipRenderer.MIN_ZOOM, -64, 320);
        assertTrue(farCamY >= 68 + SatCamPipRenderer.MIN_CLEARANCE_ABOVE_SURFACE);
        assertTrue(farCamY <= SatCamPipRenderer.MAX_SAFE_CAM_Y);

        double closeCamY = SatCamPipRenderer.computeSafeCamY(70, SatCamPipRenderer.MAX_ZOOM, -64, 320);
        assertTrue(closeCamY >= 70 + SatCamPipRenderer.MIN_CLEARANCE_ABOVE_SURFACE);

        double highPeakCamY = SatCamPipRenderer.computeSafeCamY(210, 1.0f, -64, 320);
        assertTrue(highPeakCamY >= 210 + SatCamPipRenderer.MIN_CLEARANCE_ABOVE_SURFACE);
    }

    @Test
    void liveTacticalMapZoomAndProjectionRoundTrip() {
        assertEquals(LiveTacticalMapRenderer.MIN_ZOOM, LiveTacticalMapRenderer.clampZoom(0.01f), 1e-5f);
        assertEquals(LiveTacticalMapRenderer.MAX_ZOOM, LiveTacticalMapRenderer.clampZoom(20.0f), 1e-5f);
        assertTrue(LiveTacticalMapRenderer.worldSpanX(LiveTacticalMapRenderer.MIN_ZOOM) >= 1280.0);

        float[] zooms = {0.15f, 0.50f, 1.0f, 4.0f};
        for (float z : zooms) {
            double bpp = LiveTacticalMapRenderer.blocksPerPixel(z);
            assertTrue(bpp > 0.0);
            double[] uv = LiveTacticalMapRenderer.worldToNorm(150.5, -240.25, 100.0, -200.0, z);
            double[] back = LiveTacticalMapRenderer.normToWorld(uv[0], uv[1], 100.0, -200.0, z);
            assertEquals(150.5, back[0], 1e-6);
            assertEquals(-240.25, back[1], 1e-6);
        }
    }

    @Test
    void consolePowerSanitizerRestoresTssDefaultWhenOutOfRange() {
        assertEquals(200.0f, OrbitalConsoleBlockEntity.sanitizePower(1.0f, 10.0f, 640.0f, 200.0f), 1e-4f);
        assertEquals(200.0f, OrbitalConsoleBlockEntity.sanitizePower(Float.NaN, 10.0f, 640.0f, 200.0f), 1e-4f);
        assertEquals(200.0f, OrbitalConsoleBlockEntity.sanitizePower(999.0f, 10.0f, 640.0f, 200.0f), 1e-4f);
        assertEquals(320.0f, OrbitalConsoleBlockEntity.sanitizePower(320.0f, 10.0f, 640.0f, 200.0f), 1e-4f);
    }
}
