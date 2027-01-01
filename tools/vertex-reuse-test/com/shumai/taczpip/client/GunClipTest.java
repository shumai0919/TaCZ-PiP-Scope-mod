package com.shumai.taczpip.client;

import com.mojang.blaze3d.vertex.*;
import com.tacz.guns.client.model.bedrock.*;
import org.joml.*;

public class GunClipTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        var lens = new LensBounds(.5f,.5f,.15f,.2f);
        var lenses = new LensBounds[]{lens};
        var clip = GunClip.create(new Matrix4f(), lenses, 1, 10, 1920, 1080);
        check(clip.outside(.33f,0,0)==0);
        check(clip.outside(.6f,0,0)==2 && clip.outside(0,-.8f,0)==4);
        check(GunClip.create(new Matrix4f(), lenses, 2, 10, 1920, 1080)==null);
        check(GunClip.create(new Matrix4f(), new LensBounds[]{LensBounds.INVALID}, 1, 0, 1, 1)==null);
        var two = GunClip.create(new Matrix4f(),new LensBounds[]{lens,
                new LensBounds(.9f,.5f,.05f,.05f)},2,0,1920,1080);
        check(two.outside(.8f,0,0)==0);
        var perspective = GunClip.create(new Matrix4f().perspective(1,1,.01f,100),lenses,1,0,1920,1080);
        check(perspective.outside(1,1,0)==0 && perspective.outside(2,0,1)==0);
        check(perspective.outside(.5f,0,-1)==2 && perspective.outside(.5f,0,-10)==0);

        var cache = new CubeVertexReuse();
        var pose = new PoseStack.Pose(new Matrix4f(),new Matrix3f());
        var owner = new Object();
        int[] calls = {0};
        VertexConsumer consumer=(x,y,z,r,g,b,a,u,v,o,l,nx,ny,nz)->calls[0]++;
        for (int pass=0; pass<3; pass++) {
            var vertices = new BedrockVertex[4];
            for (int i=0;i<4;i++) vertices[i]=new BedrockVertex(
                    new Vector3f(pass==1 && i<2 ? -12 : 12, i%2, 0),0,0);
            var polys = new BedrockPolygon[]{new BedrockPolygon(vertices,new Vector3f(0,0,1))};
            VertexReuseContext.clip = pass==2 ? null : clip;
            VertexReuseContext.entry = new VertexReuseContext.Entry(owner,false);
            calls[0]=0;
            check(cache.render(polys,pose,consumer,0,0,1,1,1,1) && calls[0]==4);
            VertexReuseContext.entry = new VertexReuseContext.Entry(owner,true);
            check(cache.render(polys,pose,consumer,0,0,1,1,1,1));
            check(calls[0]==(pass==0 ? 4 : 8));
        }
        System.out.println("PASS: lens guard, multiple optics, near plane, crossing geometry and fallback");
    }
}
