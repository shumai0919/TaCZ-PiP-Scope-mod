package com.shumai.taczpip.mixin;

import com.shumai.taczpip.client.ShaderLensLate;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The deferred text callback closes over its original hand buffer. Switch
 * both Font.drawInBatch and TaCZ's endBatch only during PiP display replay. */
@Mixin(targets = "com.tacz.guns.client.model.functional.TextShowRender", remap = false)
public abstract class ScopeTextBufferMixin {
    @ModifyVariable(method = "lambda$render$0(Ljava/lang/String;Lorg/joml/Matrix3f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/item/ItemDisplayContext;II)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private MultiBufferSource taczpip$textBuffer(MultiBufferSource original) {
        return ShaderLensLate.displayBuffer(original);
    }
}
