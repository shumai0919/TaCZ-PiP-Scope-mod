package com.shumai.taczpip.mixin;

import com.shumai.taczpip.PrototypeConfig;
import com.shumai.taczpip.client.VertexReuseContext;
import com.tacz.guns.client.model.functional.MuzzleFlashRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MuzzleFlashRender.class, remap = false)
public abstract class ScopeFlashMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void taczpip$flash(CallbackInfo ci) {
        if (VertexReuseContext.isInner() && !PrototypeConfig.PIP_FLASH.get()) ci.cancel();
    }
}
