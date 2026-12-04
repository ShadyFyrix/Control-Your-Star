#include "recolor.glsl"

float sharpLine(float dist, float halfW, float aa) {
    return 1.0 - smoothstep(halfW, halfW + aa, dist);
}

float starNodeOffsetX(int i) {
    return i == 0 ? -0.42 : i == 1 ? -0.40 : i == 2 ? -0.12 : i == 3 ? -0.08 : i == 4 ? 0.14 : i == 5 ? 0.30 : 0.46;
}

float starNodeOffsetZ(int i) {
    return i == 0 ? -0.22 : i == 1 ? 0.08 : i == 2 ? 0.14 : i == 3 ? -0.10 : i == 4 ? -0.14 : i == 5 ? -0.04 : 0.12;
}

vec2 starNode(int i) {
    return vec2(starNodeOffsetX(i), starNodeOffsetZ(i));
}

void main() {
    initPixel(texCoord);
    vec3 scene = sampleScene(texCoord);

    // P0: x = blastSize, y = armed (0/1), z = wardProtected (0/1), w = modeId (0..5)
    // P1: base skill RGB
    float size = P0.x;
    float warded = P0.z;
    int modeId = int(P0.w + 0.5);

    if (size > 1.0 && !skyAt(texCoord)) {
        vec3 surf = scenePosAt(texCoord);
        vec3 rd = viewDir(texCoord);
        vec3 q = surf - Target;
        float distCam = length(surf);
        float pxW = max(0.22, gPix * distCam / max(abs(rd.y), 0.25));
        float lw = max(0.32, pxW * 1.15);
        float aa = pxW * 1.10;
        float yFade = 1.0 - smoothstep(26.0, 68.0, abs(q.y));

        float lineMask = 0.0;
        float glowMask = 0.0;

        if (modeId == 0) {
            // SS-01 Railgun: clean outer beam radius + inner focal core + 4 cardinal ticks
            float r = length(q.xz);
            lineMask = max(lineMask, sharpLine(abs(r - size), lw, aa));
            float coreR = max(1.5, size * 0.22);
            lineMask = max(lineMask, 0.50 * sharpLine(abs(r - coreR), lw * 0.75, aa));
            float tick = max(
                    sdSegment2(q.xz, vec2(size * 0.90, 0.0), vec2(size * 1.06, 0.0)),
                    0.0
            );
            tick = min(tick, sdSegment2(q.xz, vec2(-size * 0.90, 0.0), vec2(-size * 1.06, 0.0)));
            tick = min(tick, sdSegment2(q.xz, vec2(0.0, size * 0.90), vec2(0.0, size * 1.06)));
            tick = min(tick, sdSegment2(q.xz, vec2(0.0, -size * 0.90), vec2(0.0, -size * 1.06)));
            lineMask = max(lineMask, 0.85 * sharpLine(tick, lw * 0.85, aa));
            glowMask = exp(-abs(r - size) / max(1.2, pxW * 4.0)) * 0.35;
        } else if (modeId == 1) {
            // SS-02 Meridian: crisp circular horizon + internal chasm grid inside perimeter
            float r = length(q.xz);
            lineMask = max(lineMask, sharpLine(abs(r - size), lw, aa));
            if (r <= size) {
                float stepSz = max(8.0, size / 4.5);
                vec2 g = abs(fract(q.xz / stepSz + 0.5) - 0.5) * stepSz;
                float gridD = min(g.x, g.y);
                lineMask = max(lineMask, 0.42 * sharpLine(gridD, lw * 0.65, aa));
            }
            glowMask = exp(-abs(r - size) / max(1.2, pxW * 4.0)) * 0.30;
        } else if (modeId == 2) {
            // SS-03 Gungnir: crisp shockwave crater perimeter + central tungsten needle point + 8 radial ticks
            float r = length(q.xz);
            lineMask = max(lineMask, sharpLine(abs(r - size), lw, aa));
            float bullR = max(2.0, size * 0.07);
            lineMask = max(lineMask, 0.90 * sharpLine(abs(r - bullR), lw * 0.90, aa));
            lineMask = max(lineMask, 0.45 * sharpLine(r, max(1.0, lw * 1.8), aa));
            float a = atan(q.z, q.x);
            float sector = abs(fract(a / (TAU / 8.0) + 0.5) - 0.5) * (TAU / 8.0) * max(r, 1.0);
            float onRim = step(size * 0.88, r) * step(r, size * 1.06);
            lineMask = max(lineMask, 0.60 * onRim * sharpLine(sector, lw * 0.75, aa));
            glowMask = exp(-abs(r - size) / max(1.2, pxW * 4.0)) * 0.32;
        } else if (modeId == 3) {
            // SS-04 Seven Stars: Big Dipper 7-star nodes + connecting beam trenches
            float span = max(12.0, size);
            vec2 p = q.xz;
            float segD = 1e6;
            for (int e = 0; e < 7; e++) {
                int aIdx = e == 0 ? 0 : e == 1 ? 1 : e == 2 ? 2 : e == 3 ? 3 : e == 4 ? 3 : e == 5 ? 4 : 5;
                int bIdx = e == 0 ? 1 : e == 1 ? 2 : e == 2 ? 3 : e == 3 ? 0 : e == 4 ? 4 : e == 5 ? 5 : 6;
                segD = min(segD, sdSegment2(p, starNode(aIdx) * span, starNode(bIdx) * span));
            }
            lineMask = max(lineMask, 0.65 * sharpLine(segD, lw * 0.80, aa));

            float nodeRingR = max(2.5, span * 0.038);
            for (int i = 0; i < 7; i++) {
                float dStar = length(p - starNode(i) * span);
                lineMask = max(lineMask, sharpLine(abs(dStar - nodeRingR), lw, aa));
                lineMask = max(lineMask, 0.70 * sharpLine(dStar, max(1.2, lw * 1.6), aa));
                glowMask = max(glowMask, exp(-abs(dStar - nodeRingR) / max(1.2, pxW * 3.5)) * 0.40);
            }
            float r = length(p);
            lineMask = max(lineMask, 0.22 * sharpLine(abs(r - span * 0.54), lw * 0.70, aa));
        } else if (modeId == 4) {
            // SS-05 Tesseract: axis-aligned hypercube square frame + 8x8 (64-cell) grid
            float halfSz = max(8.0, size * 0.5);
            vec2 ap = abs(q.xz);
            float boxD = abs(max(ap.x, ap.y) - halfSz);
            lineMask = max(lineMask, sharpLine(boxD, lw * 1.05, aa));
            if (ap.x <= halfSz && ap.y <= halfSz) {
                float cell = (halfSz * 2.0) / 8.0;
                vec2 g = abs(fract((q.xz + vec2(halfSz)) / cell + 0.5) - 0.5) * cell;
                lineMask = max(lineMask, 0.36 * sharpLine(min(g.x, g.y), lw * 0.60, aa));
            }
            glowMask = exp(-boxD / max(1.2, pxW * 4.0)) * 0.34;
        } else {
            // SS-06 Gravitia: twin planetary horizon warning rings + diagonal axis markers
            float r = length(q.xz);
            float rInner = 34.0 + 3.0 * sin(GTime * 2.2);
            float rOuter = 72.0;
            lineMask = max(lineMask, 0.85 * sharpLine(abs(r - rInner), lw, aa));
            lineMask = max(lineMask, sharpLine(abs(r - rOuter), lw * 1.1, aa));
            float diagD = min(
                    abs(q.x - q.z) * 0.7071,
                    abs(q.x + q.z) * 0.7071
            );
            float inBand = step(rOuter * 0.85, r) * step(r, rOuter * 1.12);
            lineMask = max(lineMask, 0.65 * inBand * sharpLine(diagD, lw * 0.85, aa));
            glowMask = exp(-abs(r - rOuter) / max(1.5, pxW * 4.5)) * 0.40;
        }

        lineMask *= yFade;
        glowMask *= yFade;
        if (lineMask > 0.002 || glowMask > 0.002) {
            vec3 tint = warded > 0.5 ? vec3(0.66, 0.33, 0.97) : recolor(P1.rgb);
            scene = mix(scene, tint, clamp(lineMask * 0.84, 0.0, 0.86)) + tint * (glowMask * 0.28);
        }
    }

    if (P1.w > 0.5) {
        vec3 lifted = pow(max(scene, vec3(0.0)), vec3(0.58));
        float lum = dot(lifted, vec3(0.299, 0.587, 0.114));
        vec3 nvTint = mix(lifted, vec3(lum * 0.42, lum * 1.12, lum * 0.78), 0.52);
        scene = clamp(nvTint * 1.18 + vec3(0.01, 0.04, 0.03), 0.0, 1.0);
    }

    // Ultra-subtle peripheral optical lens framing
    vec2 d = abs(texCoord - vec2(0.5)) * 2.0;
    float edge = smoothstep(0.74, 1.02, max(d.x, d.y));
    float scan = 0.5 + 0.5 * sin(texCoord.y * OutSize.y * 1.35 - GTime * 3.0);
    vec3 frameTint = P0.y > 0.5 ? vec3(1.0, 0.35, 0.30) : vec3(0.35, 0.78, 1.0);
    scene = mix(scene, scene * (0.95 + 0.05 * scan) + frameTint * (0.02 * scan), edge * 0.40);

    fragColor = vec4(scene, 1.0);
}
