import com.shumai.taczpip.client.*;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public class OpticAlignmentTest {
    private static void near(float a, float b) {
        if (!(Math.abs(a-b)<.00001f)) throw new AssertionError(a+" != "+b);
    }
    public static void main(String[] args) {
        var hand = new Matrix4f().perspective(1.1f, 1.78f, .05f, 100);
        var world = new Matrix4f().perspective(1.3f, 1.78f, .05f, 400);
        for(float angle : new float[]{-.42f,0,.08f,.42f}) for(float zoom : new float[]{1,2,4,6}) {
            var view = new Matrix4f().translation(.07f,-.04f,-.4f).rotateY(angle).rotateX(.04f);
            var ray = view.transform(new Vector4f(0,0,-1,0));
            var aim = OpticAlignment.direction(view,world,zoom);
            var expected = world.transform(new Vector4f(ray));
            near(aim.x,zoom*expected.x/expected.w);
            near(aim.y,zoom*expected.y/expected.w);
            var center = hand.transform(view.transform(new Vector4f(0,0,0,1)));
            var eye = new EyeProjection(.5f+.5f*center.x/center.w,.5f+.5f*center.y/center.w,.2f,.7f,true,center.w);
            var lens = new LensBounds(.5f,.5f,.1f,.2f,new float[0],false,1,ray.x/ray.z,ray.y/ray.z,eye);
            var proj = OpticAlignment.reticle(hand,lens,aim);
            var display = OpticAlignment.fitDisplay(proj, aim, 1.52f);
            if (OpticAlignment.fitDisplay(proj, aim, 1f) != proj) throw new AssertionError();
            for(float depth:new float[]{.1f,1,10,100}) {
                var point = view.transform(new Vector4f(.002f, .001f, -depth, 1));
                var before = proj.transform(new Vector4f(point));
                var after = display.transform(point);
                near(after.x/after.w-aim.x, 1.52f*(before.x/before.w-aim.x));
                near(after.y/after.w-aim.y, 1.52f*(before.y/before.w-aim.y));
                var mark = proj.transform(view.transform(new Vector4f(0,0,-depth,1)));
                near(mark.x/mark.w,aim.x);
                near(mark.y/mark.w,aim.y);
            }
            if (OpticAlignment.reticle(hand,LensBounds.INVALID,aim)!=hand) throw new AssertionError();
        }
        if(OpticAlignment.direction(new Matrix4f().rotateY(3.14f),world,2)!=null)throw new AssertionError();
        System.out.println("PASS: animated axis, lateral displacement, zoom, different FOVs and reticle depths");
    }
}
