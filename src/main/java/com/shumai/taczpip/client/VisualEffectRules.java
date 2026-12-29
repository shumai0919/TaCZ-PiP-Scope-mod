package com.shumai.taczpip.client;

/** Pure transition rules shared by normal and late shader composites. */
public final class VisualEffectRules {
    private VisualEffectRules() {}
    public record GunFocus(float radius1080, float opacity) {}
    private static final GunFocus HIDDEN = new GunFocus(0, 0);
    private static final float[] ZOOM = {1, 1.5f, 2, 3, 4, 6, 8};
    private static final float[] RADIUS = {14, 22, 30, 40, 50, 64, 76};

    public static GunFocus gunFocus(float ads, float zoom, float strength) {
        if (!Float.isFinite(ads) || ads <= .60f || !Float.isFinite(zoom)) return HIDDEN;
        float t = Math.min(1, (ads - .60f) / .35f);
        float fade = t * t * (3 - 2 * t);
        if (!Float.isFinite(strength) || strength <= 0) return new GunFocus(0, fade);
        if (zoom >= ZOOM[ZOOM.length - 1]) return HIDDEN;
        zoom = Math.max(1, zoom);
        int i = 0;
        while (zoom > ZOOM[i + 1]) i++;
        float fraction = (zoom - ZOOM[i]) / (ZOOM[i + 1] - ZOOM[i]);
        // Keep existing configs calibrated at 0.2, with headroom above it.
        float scale = strength <= .2f ? strength * 5 : 1 + (Math.min(1, strength) - .2f) * .625f;
        float radius = RADIUS[i] + fraction * (RADIUS[i + 1] - RADIUS[i]);
        // Only ADS transitions fade the whole layer. Defocus spreads edge coverage.
        return new GunFocus(radius * scale, fade);
    }

    public static float idle(float ads,boolean enabled,float strength) {
        if(!enabled||!Float.isFinite(ads)||!Float.isFinite(strength)||strength<=0)return 0;
        float t=Math.max(0,Math.min(1,ads/.2f));
        return Math.min(1,strength)*(1-t*t*(3-2*t));
    }
}
