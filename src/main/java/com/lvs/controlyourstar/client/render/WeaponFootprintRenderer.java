package com.lvs.controlyourstar.client.render;

import com.lvs.controlyourstar.bridge.TssBridge;
import com.lvs.controlyourstar.bridge.TssPreviewMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

/**
 * Projects the authentic TSS impact radius {@code R = skill.estimateBlastRadius(power)} onto the
 * 3D Console viewport and fullscreen {@code SAT CAM}, with subtle weapon-specific tactical markers
 * strictly bounded inside the real circular crater radius (and a compact dimensionless singularity
 * reticle for {@code SS-06 Gravitia}).
 */
public final class WeaponFootprintRenderer {
    public enum FootprintKind {
        RAILGUN,
        MERIDIAN,
        GUNGNIR,
        SEVEN_STARS,
        TESSERACT,
        GRAVITIA
    }

    @FunctionalInterface
    public interface Projector {
        double[] project(double wx, double wy, double wz);
    }

    private static final class DrawAccumulator {
        int drawn = 0;
        boolean anyOutside = false;
    }

    private WeaponFootprintRenderer() {
    }

    public static FootprintKind classify(String skillId, boolean isGravitia) {
        if (isGravitia) {
            return FootprintKind.GRAVITIA;
        }
        String norm = skillId == null ? "" : skillId.trim().toLowerCase(Locale.ROOT);
        if (norm.contains("meridian")) {
            return FootprintKind.MERIDIAN;
        }
        if (norm.contains("gungnir")) {
            return FootprintKind.GUNGNIR;
        }
        if (norm.contains("seven")) {
            return FootprintKind.SEVEN_STARS;
        }
        if (norm.contains("tesseract")) {
            return FootprintKind.TESSERACT;
        }
        if (norm.contains("gravitia") || norm.contains("gravity")) {
            return FootprintKind.GRAVITIA;
        }
        return FootprintKind.RAILGUN;
    }

    public static FootprintKind classify(TssBridge.SkillMetadata skill) {
        if (skill == null) {
            return FootprintKind.RAILGUN;
        }
        return classify(skill.id(), skill.isGravitia());
    }

    /**
     * Returns the true TSS destruction radius in blocks for directional/area strikes, or a compact
     * fixed {@code 18m} singularity core indicator for worldwide {@code Gravitia}.
     */
    public static float previewRadius(TssBridge.SkillMetadata skill, float power) {
        if (skill == null) {
            return Math.max(8.0f, power * 16.0f);
        }
        if (skill.isGravitia()) {
            return 18.0f;
        }
        return skill.estimateBlastRadius(power);
    }

    /**
     * Draws the true circular blast perimeter {@code R} plus inner tactical weapon markers strictly
     * inside {@code R}. Returns {@code true} only when a measurable blast perimeter extends off-screen.
     */
    public static boolean drawFootprint(
            GuiGraphicsExtractor g,
            TssBridge.SkillMetadata skill,
            float power,
            double cx,
            double cy,
            double cz,
            double minX,
            double minY,
            double maxX,
            double maxY,
            int primaryArgb,
            int secondaryArgb,
            Projector projector
    ) {
        FootprintKind kind = classify(skill);
        float radius = previewRadius(skill, power);
        if (radius <= 0.5f || projector == null) {
            return false;
        }
        DrawAccumulator acc = new DrawAccumulator();

        if (kind == FootprintKind.GRAVITIA) {
            drawGravitiaSingularityMarker(g, cx, cy, cz, radius, minX, minY, maxX, maxY, primaryArgb, secondaryArgb, projector, acc);
            return false;
        }

        // One crisp, authentic outer blast perimeter matching TSS real circular destruction radius R
        drawCircle(g, cx, cy, cz, radius, 48, minX, minY, maxX, maxY, primaryArgb, projector, acc);

        // Four subtle short inward cardinal ticks (N/E/S/W) on the true boundary R (no fake extra rings)
        for (int i = 0; i < 4; i++) {
            double ang = (Math.PI * 0.5) * i;
            double c = Math.cos(ang);
            double s = Math.sin(ang);
            drawSegment(g, cx + c * (radius * 0.90), cy, cz + s * (radius * 0.90),
                    cx + c * radius, cy, cz + s * radius,
                    minX, minY, maxX, maxY, secondaryArgb, projector, acc);
        }

        if (kind == FootprintKind.SEVEN_STARS) {
            drawSevenStarsDipper(g, cx, cy, cz, radius, minX, minY, maxX, maxY, secondaryArgb, projector, acc);
        } else if (kind == FootprintKind.TESSERACT) {
            double half = radius * 0.7071;
            double[] sqX = {cx - half, cx + half, cx + half, cx - half};
            double[] sqZ = {cz - half, cz - half, cz + half, cz + half};
            drawPolygon(g, sqX, sqZ, 4, cy, minX, minY, maxX, maxY, secondaryArgb, projector, acc);
        }
        return acc.anyOutside && acc.drawn == 0;
    }

    private static void drawSevenStarsDipper(
            GuiGraphicsExtractor g, double cx, double cy, double cz, float radius,
            double minX, double minY, double maxX, double maxY,
            int argb, Projector projector, DrawAccumulator acc
    ) {
        float[][] nodes = TssPreviewMode.BIG_DIPPER_NODES;
        double scale = radius * 1.4;
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {3, 4}, {4, 5}, {5, 6}};
        for (int[] e : edges) {
            double x0 = cx + nodes[e[0]][0] * scale;
            double z0 = cz + nodes[e[0]][1] * scale;
            double x1 = cx + nodes[e[1]][0] * scale;
            double z1 = cz + nodes[e[1]][1] * scale;
            drawSegment(g, x0, cy, z0, x1, cy, z1, minX, minY, maxX, maxY, argb, projector, acc);
        }
    }

    private static void drawGravitiaSingularityMarker(
            GuiGraphicsExtractor g, double cx, double cy, double cz, float r,
            double minX, double minY, double maxX, double maxY,
            int primaryArgb, int secondaryArgb, Projector projector, DrawAccumulator acc
    ) {
        double d = Math.max(4.0, r * 0.45);
        double[] ix = {cx, cx + d, cx, cx - d};
        double[] iz = {cz - d, cz, cz + d, cz};
        drawPolygon(g, ix, iz, 4, cy, minX, minY, maxX, maxY, primaryArgb, projector, acc);
        for (int i = 0; i < 4; i++) {
            double ang = Math.PI * 0.25 + (Math.PI * 0.5) * i;
            drawSegment(g, cx + Math.cos(ang) * (d * 0.55), cy, cz + Math.sin(ang) * (d * 0.55),
                    cx + Math.cos(ang) * (d * 1.15), cy, cz + Math.sin(ang) * (d * 1.15),
                    minX, minY, maxX, maxY, secondaryArgb, projector, acc);
        }
    }

    private static void drawCircle(
            GuiGraphicsExtractor g, double cx, double cy, double cz, double radius, int segs,
            double minX, double minY, double maxX, double maxY,
            int argb, Projector projector, DrawAccumulator acc
    ) {
        double[] wx = new double[segs];
        double[] wz = new double[segs];
        for (int i = 0; i < segs; i++) {
            double ang = (Math.PI * 2.0 * i) / segs;
            wx[i] = cx + Math.cos(ang) * radius;
            wz[i] = cz + Math.sin(ang) * radius;
        }
        drawPolygon(g, wx, wz, segs, cy, minX, minY, maxX, maxY, argb, projector, acc);
    }

    private static void drawPolygon(
            GuiGraphicsExtractor g, double[] wx, double[] wz, int count, double cy,
            double minX, double minY, double maxX, double maxY,
            int argb, Projector projector, DrawAccumulator acc
    ) {
        double[] sx = new double[count];
        double[] sy = new double[count];
        boolean[] valid = new boolean[count];
        for (int i = 0; i < count; i++) {
            double[] p = projector.project(wx[i], cy, wz[i]);
            if (p != null) {
                sx[i] = p[0];
                sy[i] = p[1];
                valid[i] = true;
                if (sx[i] < minX || sx[i] > maxX || sy[i] < minY || sy[i] > maxY) {
                    acc.anyOutside = true;
                }
            } else {
                acc.anyOutside = true;
            }
        }
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            if (valid[i] && valid[j]) {
                if (WhiteSpaceHubPanels.drawClippedLine(g, sx[i], sy[i], sx[j], sy[j], minX, minY, maxX, maxY, argb)) {
                    acc.drawn++;
                }
            }
        }
    }

    private static void drawSegment(
            GuiGraphicsExtractor g,
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double minX, double minY, double maxX, double maxY,
            int argb, Projector projector, DrawAccumulator acc
    ) {
        double[] p0 = projector.project(x0, y0, z0);
        double[] p1 = projector.project(x1, y1, z1);
        if (p0 == null || p1 == null) {
            acc.anyOutside = true;
            return;
        }
        if (p0[0] < minX || p0[0] > maxX || p0[1] < minY || p0[1] > maxY
                || p1[0] < minX || p1[0] > maxX || p1[1] < minY || p1[1] > maxY) {
            acc.anyOutside = true;
        }
        if (WhiteSpaceHubPanels.drawClippedLine(g, p0[0], p0[1], p1[0], p1[1], minX, minY, maxX, maxY, argb)) {
            acc.drawn++;
        }
    }
}
