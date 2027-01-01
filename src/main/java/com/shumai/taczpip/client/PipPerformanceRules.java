package com.shumai.taczpip.client;

/** Pure sizing and scheduling rules; no Minecraft or GL state. */
public final class PipPerformanceRules {
    private PipPerformanceRules() {}

    public static int distanceLimit(int chunks, int viewChunks, boolean dhLoaded) {
        // DH starts its LODs at the main view boundary, even for a clipped PiP pass.
        return dhLoaded || chunks >= viewChunks ? 0 : chunks * 16;
    }

    public record Region(int width, int height, float scaleX, float scaleY) {
        // Widen the projection without reallocating the target or rebuilding Oculus.
        public Region expanded() {
            return new Region(width, height, 1, 1);
        }

        public boolean coversIntersection(float x, float y, float rx, float ry,
                                           float px, float py, float prx, float pry) {
            float left = Math.max(x-rx, px-prx), right = Math.min(x+rx, px+prx);
            float bottom = Math.max(y-ry, py-pry), top = Math.min(y+ry, py+pry);
            if (left >= right || bottom >= top) return true;
            // Distortion samples toward the lens center. Include it and the
            // peripheral sampling radius even when the pupil is nearly closed.
            left = Math.min(left, x) - .025f*rx;
            right = Math.max(right, x) + .025f*rx;
            bottom = Math.min(bottom, y) - .025f*ry;
            top = Math.max(top, y) + .025f*ry;
            return covers((left+right)/2, (bottom+top)/2, (right-left)/2, (top-bottom)/2);
        }

        public boolean covers(float x, float y, float rx, float ry) {
            // Leave space for the peripheral blur taps and camera movement.
            return (scaleX == 1 || (Math.abs(x - .5f) + rx * 1.04f) * scaleX <= .48f)
                    && (scaleY == 1 || (Math.abs(y - .5f) + ry * 1.04f) * scaleY <= .48f);
        }
    }

    // Stable dimensions across sway and ADS. Keep the central 85% of the short
    // axis plus the same number of pixels horizontally, with even pixel margins.
    public static Region region(int width, int height, boolean crop) {
        if (!crop) return new Region(width, height, 1, 1);
        int side = Math.max(1, Math.round(Math.min(width, height) * .85f));
        int w = width - 2 * ((width - side) / 2);
        int h = height - 2 * ((height - side) / 2);
        return new Region(w, h, (float)width / w, (float)height / h);
    }

    // Keep 20% extra field on each axis for jitter and moving geometry.
    // Cap culling at 8x even for extreme zooms, without limiting optical zoom.
    public static float cullScale(float zoom, float cropScale) {
        float factor = zoom * cropScale;
        return Float.isFinite(factor) ? Math.max(1f, Math.min(8f, factor / 1.2f)) : 1f;
    }

    public static int dimension(int full, int percent) {
        return Math.max(1, (int)Math.round(full * Math.max(25, Math.min(100, percent)) / 100.0));
    }

    /** Select a presentation frame near each deadline without sleeping or queuing work. */
    public static final class UpdateClock {
        private long lastFrame, lastUpdate, deadline, frameEstimate;
        private int rate = -1;

        public boolean poll(boolean cached, long now, int fps) {
            long dt = now - lastFrame;
            lastFrame = now;
            if (fps <= 0) {
                rate = 0;
                return true;
            }
            long period = 1_000_000_000L / fps;
            long late = now - deadline;
            if (!cached || fps != rate || dt < 0 || late >= period) {
                // Start a new timeline after a cache miss, rate change or missed period.
                rate = fps;
                lastUpdate = now;
                deadline = now + period;
                frameEstimate = 0;
                return true;
            }
            // Estimate the nearest game frame, limiting early presentation to a quarter period.
            frameEstimate += (Math.min(dt, period) - frameEstimate) / 8;
            long lead = Math.min(frameEstimate / 2, period / 4);
            if (late < -lead || now - lastUpdate < period / 2) return false;
            lastUpdate = now;
            // Carry small timing errors, but never schedule a burst after a slow frame.
            deadline = now + period - Math.min(late, period / 2);
            return true;
        }
    }
}
