package com.shumai.taczpip.client;

/** The bypass intentionally does not depend on held/rendered item identity. */
public final class FovRules {
    private FovRules() {}
    public static float fitLens(float fov, float normalizedHeight, int percent) {
        if (!(fov > 0 && fov < 180 && normalizedHeight > 0 && Float.isFinite(normalizedHeight))) return fov;
        double tangent = Math.tan(Math.toRadians(fov) * .5);
        double scale = Math.min(2, percent * .01 * tangent / normalizedHeight);
        return scale <= 1 ? fov : (float)Math.toDegrees(2 * Math.atan(tangent / scale));
    }
    public static float modelFov(boolean pipOptic, float base, float ads) {
        return pipOptic && base > 0 && base < 180 && ads < base ? base : ads;
    }
    public static boolean bypass(boolean enabled, boolean worldPass, boolean firstPerson, boolean localCamera) {
        return enabled && worldPass && firstPerson && localCamera;
    }
}
