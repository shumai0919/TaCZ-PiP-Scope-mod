import com.shumai.taczpip.client.PipPerformanceRules;

public class PipPerformanceRulesTest {
    public static void main(String[] args) {
        check(PipPerformanceRules.distanceLimit(0, 20, false) == 0);
        check(PipPerformanceRules.distanceLimit(4, 20, false) == 64);
        check(PipPerformanceRules.distanceLimit(4, 20, true) == 0);
        check(PipPerformanceRules.distanceLimit(20, 20, false) == 0);
        check(PipPerformanceRules.distanceLimit(32, 20, false) == 0);
        var full = PipPerformanceRules.region(1440, 810, false);
        check(full.width()==1440 && full.height()==810 && full.scaleX()==1 && full.scaleY()==1);
        var crop = PipPerformanceRules.region(1440, 810, true);
        check(crop.covers(.5f,.5f,.16f,.28f));
        check(!crop.covers(.7f,.5f,.16f,.28f));
        check(!crop.covers(.5f,.5f,.3f,.45f));
        check(crop.coversIntersection(.9f,.8f,.08f,.1f,.5f,.5f,.03f,.05f));
        check(crop.coversIntersection(.65f,.5f,.15f,.25f,.5f,.5f,.04f,.08f));
        check(!crop.coversIntersection(.65f,.5f,.15f,.25f,.65f,.5f,.15f,.25f));
        check(crop.width()*crop.height() < full.width()*full.height()/2);
        var expanded = crop.expanded();
        check(expanded.scaleX()==1 && expanded.scaleY()==1);
        check(expanded.covers(.7f,.5f,.16f,.28f));
        for (int i=0;i<100;i++) {
            var frame = i%2==0 ? crop : expanded;
            check(frame.width()==crop.width() && frame.height()==crop.height());
        }
        for(int w:new int[]{1,641,1440,2560}) for(int h:new int[]{1,481,810,1440}) {
            var region=PipPerformanceRules.region(w,h,true);
            check(region.expanded().width()==region.width() && region.expanded().height()==region.height());
            check(region.expanded().expanded().equals(region.expanded()));
            check(region.width()>0 && region.width()<=w && (w-region.width())%2==0);
            check(region.height()>0 && region.height()<=h && (h-region.height())%2==0);
            for(float p:new float[]{-.3f,0,.1f,.35f}) {
                check(Math.abs(p*region.scaleX()*region.width()-p*w)<.001f);
                check(Math.abs(p*region.scaleY()*region.height()-p*h)<.001f);
            }
        }
        check(PipPerformanceRules.dimension(1920, 100) == 1920);
        check(PipPerformanceRules.dimension(1920, 75) == 1440);
        check(PipPerformanceRules.dimension(1080, 50) == 540);
        check(PipPerformanceRules.dimension(1, 25) == 1);
        check(PipPerformanceRules.dimension(1920, -1) == 480);
        check(PipPerformanceRules.dimension(1920, 150) == 1920);
        check(PipPerformanceRules.due(false, 1, 1, 1)); // Invalidated/first frame.
        check(PipPerformanceRules.due(true, 1, 1, 0)); // Unlimited.
        check(!PipPerformanceRules.due(true, 33_333_332, 0, 30));
        check(PipPerformanceRules.due(true, 33_333_333, 0, 30));
        check(PipPerformanceRules.due(true, 0, 1, 30)); // Clock rollback.
        check(!PipPerformanceRules.due(true, 999_999_999, 0, 1));
        check(PipPerformanceRules.due(true, 1_000_000_000, 0, 1));
        System.out.println("PASS: PiP dimensions, bounds, unlimited/capped updates, invalidation, clock rollback");
    }
    private static void check(boolean valid) { if (!valid) throw new AssertionError(); }
}
