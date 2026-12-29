package com.shumai.taczpip.mixin;

import com.shumai.taczpip.client.EmbeddiumCompat;
import com.shumai.taczpip.client.ScopeFramebufferPrototype;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.NVUniformBufferUnifiedMemory;
import org.lwjgl.opengl.NVVertexBufferUnifiedMemory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Acedium 0.2.7-beta draws the previous commands, then builds the next
 * frame's visibility and indirect commands using the current depth buffer. */
@Pseudo
@Mixin(targets = "me.cortex.nvidium.RenderPipeline", remap = false)
public abstract class AcediumPipelineMixin {
    // Only the late PiP pass has a completed main view at the same camera.
    // Leave the new projection in sceneUniform for renderTranslucent().
    @Inject(method = "renderFrame(Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;DDD)V",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL42;glMemoryBarrier(I)V",
                    ordinal = 0, shift = At.Shift.AFTER), cancellable = true, require = 0)
    private void taczpip$keepMainVisibility(CallbackInfo ci) {
        if (!ScopeFramebufferPrototype.isRenderingWorld() || !EmbeddiumCompat.reuseMainTerrain()) return;
        if (!EmbeddiumCompat.acediumActive()) return;

        // Mirror renderFrame's normal exit. The visibility pass has not yet
        // changed color/depth write masks or enabled representative fragments.
        GL42.glDisableClientState(NVUniformBufferUnifiedMemory.GL_UNIFORM_BUFFER_UNIFIED_NV);
        GL42.glDisableClientState(NVVertexBufferUnifiedMemory.GL_VERTEX_ATTRIB_ARRAY_UNIFIED_NV);
        GL42.glDisableClientState(NVVertexBufferUnifiedMemory.GL_ELEMENT_ARRAY_UNIFIED_NV);
        GL42.glDisableClientState(0x8F40); // GL_DRAW_INDIRECT_UNIFIED_NV
        GL42.glDepthFunc(GL11.GL_LEQUAL);
        GL42.glDisable(GL11.GL_DEPTH_TEST);
        ci.cancel();
    }
}
