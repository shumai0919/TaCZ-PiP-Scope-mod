package com.shumai.taczpip.client;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Project the animated muzzle direction into the uncropped PiP view. */
public final class OpticAlignment {
    private OpticAlignment() {}

    /** Scale the display plane about its projected aim point, including off-center poses. */
    public static Matrix4f fitDisplay(Matrix4f aligned, Vector4f aim, float scale) {
        if (scale == 1f || !Float.isFinite(scale) || scale <= 0f) return aligned;
        float x = aim == null ? -aligned.m20() : aim.x;
        float y = aim == null ? -aligned.m21() : aim.y;
        return new Matrix4f().translation(x * (1f - scale), y * (1f - scale), 0)
                .scale(scale, scale, 1f).mul(aligned);
    }

    public static Vector4f direction(Matrix4f view, Matrix4f world, float zoom) {
        // w=0 ignores sideways motion of the weapon. Only rotation changes aim.
        var ray = view.transform(new Vector4f(0, 0, -1, 0));
        var clip = world.transform(ray);
        if (!(clip.w > 1e-6f) || !clip.isFinite()) return null;
        return new Vector4f(zoom * clip.x / clip.w, zoom * clip.y / clip.w, 0, 1);
    }

    public static Matrix4f reticle(Matrix4f hand, LensBounds lens, Vector4f aim) {
        var eye = lens.eye();
        if (eye == null || !eye.visible() || !eye.finite() || !lens.valid() || eye.depth() <= 0) return hand;
        var axis = hand.transform(new Vector4f(-lens.tiltX(), -lens.tiltY(), -1, 0));
        if (!(axis.w > 1e-6f) || !axis.isFinite()) return hand;
        float x = axis.x / axis.w, y = axis.y / axis.w;
        // Translate the projected optical line through the camera. Its points
        // then coincide at every depth, including distant pack reticle planes.
        float dx = (x - (2 * eye.centerX() - 1)) * eye.depth();
        float dy = (y - (2 * eye.centerY() - 1)) * eye.depth();
        Matrix4f result = new Matrix4f(hand);
        result.m30(hand.m30() + dx).m31(hand.m31() + dy);
        if (aim != null) result.translateLocal(aim.x - x, aim.y - y, 0);
        return result;
    }
}
