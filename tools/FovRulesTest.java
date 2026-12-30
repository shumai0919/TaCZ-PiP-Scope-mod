import com.shumai.taczpip.client.FovRules;

public final class FovRulesTest {
    public static void main(String[] args) {
        for (int flags = 0; flags < 16; flags++) {
            boolean actual = FovRules.bypass((flags & 1) != 0, (flags & 2) != 0,
                    (flags & 4) != 0, (flags & 8) != 0);
            if (actual != (flags == 15)) throw new AssertionError("FOV flags " + flags);
        }
        for (float base : new float[]{60, 70}) {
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
