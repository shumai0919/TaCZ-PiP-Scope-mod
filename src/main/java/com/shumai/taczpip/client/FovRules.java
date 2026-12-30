package com.shumai.taczpip.client;

/** The bypass intentionally does not depend on held/rendered item identity. */
public final class FovRules {
    private FovRules() {}
    public static float modelFov(boolean pipOptic, float base, float ads) {
        return pipOptic && base > 0 && base < 180 && ads < base ? base : ads;
    }
    public static boolean bypass(boolean enabled, boolean worldPass, boolean firstPerson, boolean localCamera) {
        return enabled && worldPass && firstPerson && localCamera;
    }
}
