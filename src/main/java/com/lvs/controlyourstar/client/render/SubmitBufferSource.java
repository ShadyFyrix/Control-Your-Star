package com.lvs.controlyourstar.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight adapter bridging {@link MultiBufferSource} custom geometry helpers onto
 * Minecraft 1.21.9+'s {@link SubmitNodeCollector#submitCustomGeometry}.
 */
public final class SubmitBufferSource {
    private static final class RecordedVertex {
        float x, y, z;
        int r = 255, g = 255, b = 255, a = 255;
        float u, v;
        int u1 = 0, v1 = 10;
        int u2 = 240, v2 = 240;
        float nx = 0f, ny = 1f, nz = 0f;
    }

    private static final class RecordingConsumer implements VertexConsumer {
        final List<RecordedVertex> vertices = new ArrayList<>(64);
        private RecordedVertex current;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            current = new RecordedVertex();
            current.x = x;
            current.y = y;
            current.z = z;
            vertices.add(current);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            if (current != null) {
                current.r = r;
                current.g = g;
                current.b = b;
                current.a = a;
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (current != null) {
                current.u = u;
                current.v = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            if (current != null) {
                current.u1 = u;
                current.v1 = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            if (current != null) {
                current.u2 = u;
                current.v2 = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float nx, float ny, float nz) {
            if (current != null) {
                current.nx = nx;
                current.ny = ny;
                current.nz = nz;
            }
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }

    private final Map<RenderType, RecordingConsumer> buffers = new LinkedHashMap<>();

    public VertexConsumer getBuffer(RenderType renderType) {
        return buffers.computeIfAbsent(renderType, k -> new RecordingConsumer());
    }

    public void flushTo(SubmitNodeCollector collector) {
        PoseStack identity = new PoseStack();
        for (Map.Entry<RenderType, RecordingConsumer> entry : buffers.entrySet()) {
            List<RecordedVertex> verts = entry.getValue().vertices;
            if (verts.isEmpty()) {
                continue;
            }
            collector.submitCustomGeometry(identity, entry.getKey(), (pose, vc) -> {
                for (RecordedVertex v : verts) {
                    vc.addVertex(v.x, v.y, v.z)
                            .setColor(v.r, v.g, v.b, v.a)
                            .setUv(v.u, v.v)
                            .setUv1(v.u1, v.v1)
                            .setUv2(v.u2, v.v2)
                            .setNormal(v.nx, v.ny, v.nz);
                }
            });
        }
        buffers.clear();
    }
}
