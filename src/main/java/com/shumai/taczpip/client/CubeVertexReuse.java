package com.shumai.taczpip.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.model.bedrock.BedrockPolygon;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Only caches transformed positions/normals. UV, color, light and Oculus extensions stay live. */
public final class CubeVertexReuse {
    private final Matrix4f pose = new Matrix4f();
    private final Matrix3f normal = new Matrix3f();
    private final Vector4f positionScratch = new Vector4f();
    private final Vector3f normalScratch = new Vector3f();
    // Store each face normal once. The second pass still reads live UVs and lighting.
    private float[] data = new float[0];
    private boolean outside;
    private Object owner;
    private long frame = -1;

    public boolean render(BedrockPolygon[] polygons, PoseStack.Pose current, VertexConsumer consumer,
                          int light, int overlay, float r, float g, float b, float a) {
        var scope = VertexReuseContext.current();
        if (scope == null || scope.owner() == null) return false;
        if (scope.replay()) {
            if (frame != VertexReuseContext.frame() || owner != scope.owner()
                    || !pose.equals(current.pose()) || !normal.equals(current.normal())
                    || !sameGeometry(polygons)) return false;
            if (outside) return true;
            int i = 0;
            for (var polygon : polygons) {
                float nx = data[i+3], ny = data[i+4], nz = data[i+5];
                i += 6;
                for (var vertex : polygon.vertices) {
                    consumer.vertex(data[i+3], data[i+4], data[i+5], r, g, b, a, vertex.u, vertex.v,
                            overlay, light, nx, ny, nz);
                    i += 6;
                }
            }
            return true;
        }
        frame = -1;
        int size = 0;
        for (var polygon : polygons) size += 6 + polygon.vertices.length * 6;
        if (data.length != size) data = new float[size];
        pose.set(current.pose());
        normal.set(current.normal());
        int i = 0;
        for (var polygon : polygons) {
            var n = polygon.normal;
            normalScratch.set(n).mul(normal);
            data[i] = n.x(); data[i+1] = n.y(); data[i+2] = n.z();
            data[i+3] = normalScratch.x(); data[i+4] = normalScratch.y(); data[i+5] = normalScratch.z();
            i += 6;
            for (var vertex : polygon.vertices) {
                var v = vertex.pos;
                data[i] = v.x(); data[i+1] = v.y(); data[i+2] = v.z();
                positionScratch.set(v.x()/16f, v.y()/16f, v.z()/16f, 1f).mul(pose);
                data[i+3] = positionScratch.x(); data[i+4] = positionScratch.y(); data[i+5] = positionScratch.z();
                consumer.vertex(data[i+3], data[i+4], data[i+5], r, g, b, a, vertex.u, vertex.v,
                        overlay, light, normalScratch.x(), normalScratch.y(), normalScratch.z());
                i += 6;
            }
        }
        owner = scope.owner();
        frame = VertexReuseContext.frame();
        return true;
    }

    // Validate the whole cube before emitting anything so fallback cannot duplicate vertices.
    private boolean sameGeometry(BedrockPolygon[] polygons) {
        GunClip clip = VertexReuseContext.clip;
        int mask = clip == null ? 0 : 15;
        int i = 0;
        for (var polygon : polygons) {
            var n = polygon.normal;
            if (i + 6 > data.length || data[i] != n.x() || data[i+1] != n.y() || data[i+2] != n.z()) return false;
            i += 6;
            for (var vertex : polygon.vertices) {
                var v = vertex.pos;
                if (i + 6 > data.length || data[i] != v.x() || data[i+1] != v.y() || data[i+2] != v.z()) return false;
                if (mask != 0) mask &= clip.outside(data[i+3], data[i+4], data[i+5]);
                i += 6;
            }
        }
        outside = mask != 0;
        return i == data.length;
    }
}
