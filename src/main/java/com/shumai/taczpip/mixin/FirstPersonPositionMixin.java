package com.shumai.taczpip.mixin;
import com.shumai.taczpip.client.OpticsPolicy;
import com.tacz.guns.util.math.MathUtil;
import org.joml.Matrix4f;
import com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor;
import com.tacz.guns.client.event.FirstPersonRenderGunEvent;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.shumai.taczpip.client.ScopeFramebufferPrototype;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = FirstPersonRenderGunEvent.class, remap = false)
public abstract class FirstPersonPositionMixin {
    // TaCZ passes the same smoothed value to movement and sight positioning.
    // Observe it once without advancing TaCZ's dynamics a second time.
    @ModifyArg(method = "applyFirstPersonGunTransform", index = 1, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/client/event/FirstPersonRenderGunEvent;applyGunMovements(Lcom/tacz/guns/client/model/BedrockGunModel;FF)V"))
    private static float taczpip$trackPose(float progress) {
        ScopeFramebufferPrototype.recordHandProgress(progress);
        return progress;
    }

    // Both supported versions interpolate sight switch, idle, ADS, then refit.
    // Keep the idle depth while retaining the ADS rotation and optical alignment.
    @Redirect(method = "applyFirstPersonPositioningTransform", require = 1, at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/util/math/MathUtil;applyMatrixLerp(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;F)V",
            ordinal = 2))
    private static void taczpip$adsDepth(Matrix4f idle, Matrix4f aim, Matrix4f result, float progress) {
        float depth = idle.m32();
        MathUtil.applyMatrixLerp(idle, aim, result, progress);
        if (OpticsPolicy.suppressAdsZoom()) result.m32(depth);
    }

    // TaCZ 1.2 can add a separate Z curve after the ADS interpolation.
    @Redirect(method = "applyFirstPersonPositioningTransform", require = 0, at = @At(value = "INVOKE",
            target = "Lorg/joml/Matrix4f;m32(F)Lorg/joml/Matrix4f;"))
    private static Matrix4f taczpip$adsDepthCurve(Matrix4f pose, float depth) {
        return OpticsPolicy.suppressAdsZoom() ? pose : pose.m32(depth);
    }

    @Redirect(method = "applyFirstPersonPositioningTransform", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/item/nbt/AttachmentItemDataAccessor;getZoomNumberFromTag(Lnet/minecraft/nbt/CompoundTag;)I"))
    private static int taczpip$fixedEyePosition(CompoundTag tag) {
        return OpticsPolicy.modelViewStage(AttachmentItemDataAccessor.getZoomNumberFromTag(tag));
    }
}
