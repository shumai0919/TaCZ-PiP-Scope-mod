package com.shumai.taczpip.client;

import org.joml.Matrix4f;

/** Conservative clip planes for the gun layer only. Coordinates use the bottom-left origin. */
public final class GunClip {
    private final Matrix4f clip;
    private final float left, right, bottom, top;

    private GunClip(Matrix4f clip, float left, float right, float bottom, float top) {
        this.clip = clip;
        this.left = left;
        this.right = right;
        this.bottom = bottom;
        this.top = top;
    }

    static GunClip create(Matrix4f clip, LensBounds[] lenses, int count, float radius1080,
                          int width, int height) {
        if (count == 0 || count != lenses.length || width < 1 || height < 1
                || !Float.isFinite(radius1080) || radius1080 < 0 || !clip.isFinite()) return null;
        float x0 = 1, x1 = 0, y0 = 1, y1 = 0;
        for (LensBounds lens : lenses) {
            if (lens == null || !lens.valid()) return null;
            x0 = Math.min(x0, lens.x() - lens.rx());
            x1 = Math.max(x1, lens.x() + lens.rx());
            y0 = Math.min(y0, lens.y() - lens.ry());
            y1 = Math.max(y1, lens.y() + lens.ry());
        }
        // Two tap intervals plus a conservative mip/filter footprint and raster margin.
        float pad = 8f + 3f * radius1080 * height / 1080f;
        return new GunClip(clip, 2 * (x0 - pad / width) - 1, 2 * (x1 + pad / width) - 1,
                2 * (y0 - pad / height) - 1, 2 * (y1 + pad / height) - 1);
    }

    // A shared outside bit across ALL vertices proves the entire cube is invisible.
    // Keep geometry crossing the eye plane, even during large reload animations.
    int outside(float x, float y, float z) {
        float w = clip.m03()*x + clip.m13()*y + clip.m23()*z + clip.m33();
        if (!(w > 0.00001f) || !Float.isFinite(w)) return 0;
        float u = clip.m00()*x + clip.m10()*y + clip.m20()*z + clip.m30();
        float v = clip.m01()*x + clip.m11()*y + clip.m21()*z + clip.m31();
        if (!Float.isFinite(u) || !Float.isFinite(v)) return 0;
        return (u < left*w ? 1 : u > right*w ? 2 : 0)
                | (v < bottom*w ? 4 : v > top*w ? 8 : 0);
    }
}
