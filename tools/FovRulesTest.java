import com.shumai.taczpip.client.FovRules;

public final class FovRulesTest {
    public static void main(String[] args) {
        for (int flags = 0; flags < 16; flags++) {
            boolean actual = FovRules.bypass((flags & 1) != 0, (flags & 2) != 0,
                    (flags & 4) != 0, (flags & 8) != 0);
            if (actual != (flags == 15)) throw new AssertionError("FOV flags " + flags);
        }
        for (float base : new float[]{60, 70}) {
            float tangent = (float)Math.tan(Math.toRadians(base) / 2);
            for (float size : new float[]{.04f, .09f, .14f, .18f, .32f}) {
                float fitted = FovRules.fitLens(base, size * tangent, 18);
                double actual = size * tangent / Math.tan(Math.toRadians(fitted) / 2);
                double expected = Math.max(size, Math.min(.18, size * 2));
                if (Math.abs(actual - expected) > .00001) throw new AssertionError("Lens height " + size);
            }
            if (FovRules.fitLens(base, Float.NaN, 18) != base) throw new AssertionError("Invalid lens");
            for (float ads : new float[]{10, 30, 40, 55, 60, 70, 75}) {
                if (FovRules.modelFov(false, base, ads) != ads
                        || FovRules.modelFov(true, base, ads) != Math.max(base, ads))
                    throw new AssertionError("ADS endpoints");
            }
        }
        System.out.println("ADS model FOV: PiP and native cases passed");
        System.out.println("FovRules: all 16 configurations passed");
    }
}
