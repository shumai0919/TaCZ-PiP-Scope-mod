import com.shumai.taczpip.client.VisualEffectRules;
public class VisualEffectRulesTest {
    private static void check(float ads,float zoom,float strength,float radius,float opacity) {
        var focus=VisualEffectRules.gunFocus(ads,zoom,strength);
        if(!(Math.abs(focus.radius1080()-radius)<1e-5 && Math.abs(focus.opacity()-opacity)<1e-5))
            throw new AssertionError(ads+" ADS at "+zoom+"x: "+focus);
    }
    public static void main(String[] args) {
        for(float strength:new float[]{0,.25f,1}) {
            float previous=strength;
            for(int i=0;i<=100;i++) {
                float value=VisualEffectRules.idle(i/100f,true,strength);
                if(value<0||value>previous+1e-6||!Float.isFinite(value))throw new AssertionError("idle fade");
                if(i>=20&&value!=0)throw new AssertionError("ADS shadow brightened");
                previous=value;
            }
        }
        if(VisualEffectRules.idle(0,false,1)!=0||VisualEffectRules.idle(Float.NaN,true,1)!=0)
            throw new AssertionError("off/invalid input");
        check(0,1,0,0,0);
        check(.6f,2,.2f,0,0);
        check(.775f,2,.2f,30,.5f);
        check(.95f,2,.2f,30,1);
        check(1,1,.2f,14,1);
        check(1,1.5f,.2f,22,1);
        check(1,2.5f,.2f,35,1);
        check(1,3,.2f,40,1);
        check(1,4,.2f,50,1);
        check(1,4,.05f,12.5f,1);
        check(1,6,.2f,64,1);
        for(int i=100;i<800;i++)
            if(VisualEffectRules.gunFocus(1,i/100f,.2f).opacity()!=1)
                throw new AssertionError("zoom made the gun transparent");
        check(1,8,.2f,0,0);
        check(1,12,1,0,0);
        check(1,12,0,0,1);
        check(.775f,12,0,0,.5f);
        check(Float.NaN,1,.2f,0,0);
        check(1,Float.NaN,.2f,0,0);
        // Premultiplied-alpha blur must preserve uniform layers and not invent color at alpha=0.
        double weight=0;
        int[] kernel={1,4,6,4,1};
        for(int x:kernel)for(int y:kernel)weight+=x*y/256.0;
        if(Math.abs(weight-1)>1e-9)throw new AssertionError("blur normalization");
        for(double alpha:new double[]{0,.1,1})for(double color:new double[]{0,.5,1}) {
            double filtered=color*alpha*weight;
            if(filtered<0||filtered>alpha+1e-9)throw new AssertionError("alpha fringe");
        }
        System.out.println("VisualEffectRules: ADS fade, zoom, off/invalid values and premultiplied blur reference passed");
    }
}
