package com.shumai.taczpip.mixin;
import com.shumai.taczpip.client.OpticsPolicy;
import com.shumai.taczpip.client.FovRules;
import com.shumai.taczpip.PrototypeConfig;
import net.minecraft.client.Minecraft;
import com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor;
import com.tacz.guns.client.event.CameraSetupEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CameraSetupEvent.class, remap = false)
public abstract class CameraSetupEventMixin {
    // Cancel only TaCZ zoom, preserving vanilla movement and other mods' FOV.
    @Inject(method = "applyScopeMagnification", at = @At("HEAD"), cancellable = true)
    private static void taczpip$worldFov(ViewportEvent.ComputeFov event, CallbackInfo ci) {
        var mc = Minecraft.getInstance();
        // Empty hand and rendered/held item transitions must take the same path.
        // TaCZ's asynchronous dynamics otherwise resumes from an obsolete target.
        if (FovRules.bypass(PrototypeConfig.ENABLED.get() && !OpticsPolicy.useNativeHud(), event.usedConfiguredFov(),
                mc.options.getCameraType().isFirstPerson(),
                mc.player != null && event.getCamera().getEntity() == mc.player)) ci.cancel();
    }
    // Keep TaCZ's own hip FOV, ADS curve and smoothing. Only change
    // the end value of the hand projection interpolation, before smoothing.
    @Group(name = "pipModelFov", min = 1, max = 2)
    @ModifyArg(method = "applyGunModelFovModifying", index = 2, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;m_14179_(FFF)F"))
    private static float taczpip$pipModelFov(float progress, float base, float ads) {
        boolean optical = OpticsPolicy.suppressAdsZoom();
        float endpoint = FovRules.modelFov(optical, base, ads);
        return optical && PrototypeConfig.FIT_SMALL_SCOPES.get()
                ? com.shumai.taczpip.client.ScopeSizeController.endpoint(endpoint) : endpoint;
    }
    @Group(name = "pipModelFov", min = 1, max = 2)
    @ModifyArg(method = "applyGunModelFovModifying", index = 2, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;lerp(FFF)F"))
    private static float taczpip$pipModelFovDev(float progress, float base, float ads) {
        return taczpip$pipModelFov(progress, base, ads);
    }
    @Redirect(method = "applyGunModelFovModifying", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/item/nbt/AttachmentItemDataAccessor;getZoomNumberFromTag(Lnet/minecraft/nbt/CompoundTag;)I"))
    private static int taczpip$fixedModelFov(CompoundTag tag) {
        return OpticsPolicy.modelViewStage(AttachmentItemDataAccessor.getZoomNumberFromTag(tag));
    }
}
