package com.shumai.taczpip.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.shumai.taczpip.PrototypeConfig;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;

/** Full-view gun layer keeps a blur guard band independent of the cropped world. */
public final class ScopeGunResolution {
    private static TextureTarget gunTarget;
    private ScopeGunResolution() {}

    public static void render(float zoom, Runnable gun) {
        float strength = PrototypeConfig.LENS_EFFECTS.get() && PrototypeConfig.GUN_FOCUS_BLUR.get()
                ? PrototypeConfig.GUN_BLUR_STRENGTH.get().floatValue() : 0f;
        var focus = VisualEffectRules.gunFocus(ScopeLensComposite.aimingProgress(), zoom, strength);
        if (focus.opacity() <= 0 || !GL11.glIsEnabled(GL11.GL_STENCIL_TEST)) return;
        var lens = ScopeFramebufferPrototype.lensTarget();
        var mc = Minecraft.getInstance();
        var main = mc.getMainRenderTarget();
        var shader = ScopeImageShader.gunComposite();
        if (lens == null) return;
        int percent = PrototypeConfig.PIP_RESOLUTION.get();
        int width = PipPerformanceRules.dimension(main.width, percent);
        int height = PipPerformanceRules.dimension(main.height, percent);
        if (focus.radius1080() == 0 && focus.opacity() == 1 && width == main.width && height == main.height) {
            LensDepthReset.clear();
            drawModel(gun, focus.radius1080(), width, height);
            return;
        }
        if (shader == null) return;
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4]; GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST), blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int sr = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dr = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int sa = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), da = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int er = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB), ea = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
        int stencilMask = GL11.glGetInteger(GL11.GL_STENCIL_WRITEMASK);
        int stencilFunc = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
        int stencilRef = GL11.glGetInteger(GL11.GL_STENCIL_REF);
        int stencilValueMask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK);
        var oldShader = RenderSystem.getShader();
        int texture = RenderSystem.getShaderTexture(0);
        var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        try {
            if (gunTarget == null || gunTarget.width != width || gunTarget.height != height) {
                if (gunTarget == null) gunTarget = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                else gunTarget.resize(width, height, Minecraft.ON_OSX);
                gunTarget.setFilterMode(GL11.GL_LINEAR);
            }
            mc.mainRenderTarget = gunTarget;
            // Clear in place. RenderTarget.clear would unbind the target before the draw.
            gunTarget.bindWrite(true);
            RenderSystem.depthMask(true);
            RenderSystem.clearColor(0, 0, 0, 0);
            RenderSystem.clearDepth(1.0);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.enableDepthTest();
            drawModel(gun, focus.radius1080(), width, height);

            mc.mainRenderTarget = main;
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            // Use the ORIGINAL full-resolution ocular stencil. No scaled stencil/depth copy.
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            RenderSystem.stencilFunc(stencilFunc, stencilRef, stencilValueMask);
            RenderSystem.stencilMask(0);
            RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.disableCull();
            modelView.setIdentity(); RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), sorting);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, gunTarget.getColorTextureId());
            float step = focus.radius1080() * main.height / 2160f;
            float texels = step * gunTarget.height / main.height;
            float lod = texels > 1 ? (float)(Math.log(texels) / Math.log(2)) : 0;
            if (lod > 0) prepareBlurLevels((int)Math.ceil(lod));
            shader.safeGetUniform("GunBlurStep").set(step/main.width, step/main.height);
            shader.safeGetUniform("GunLod").set(lod);
            shader.safeGetUniform("GunOpacity").set(focus.opacity());
            RenderSystem.enableBlend();
            var buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buffer.vertex(-1,-1,0).uv(0,0).endVertex();
            buffer.vertex(1,-1,0).uv(1,0).endVertex();
            buffer.vertex(1,1,0).uv(1,1).endVertex();
            buffer.vertex(-1,1,0).uv(0,1).endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            mc.mainRenderTarget = main;
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            RenderSystem.stencilMask(stencilMask);
            RenderSystem.stencilFunc(stencilFunc, stencilRef, stencilValueMask);
            RenderSystem.blendFuncSeparate(sr,dr,sa,da); GL20.glBlendEquationSeparate(er,ea);
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            RenderSystem.depthMask(write);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            RenderSystem.setShaderTexture(0,texture); RenderSystem.setShader(() -> oldShader);
            RenderSystem.setProjectionMatrix(projection,sorting);
            modelView.popPose(); RenderSystem.applyModelViewMatrix();
        }
    }
    private static void drawModel(Runnable gun, float radius1080, int width, int height) {
        // Both the immediate vanilla pass and the late shader pass now use the
        // current gun projection. Never clip the normal first-person draw.
        GunClip previous = VertexReuseContext.clip;
        try {
            VertexReuseContext.clip = ScopeLensComposite.gunClip(radius1080, width, height);
            gun.run();
        } finally {
            VertexReuseContext.clip = previous;
        }
    }

    // Average the transparent gun layer before sampling widely spaced taps.
    // Only build levels actually needed for this zoom and PiP resolution.
    private static void prepareBlurLevels(int levels) {
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, gunTarget.getColorTextureId());
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, levels);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        } finally {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previous);
        }
    }

    public static void release() {
        if (gunTarget != null) { gunTarget.destroyBuffers(); gunTarget = null; }
    }
}
