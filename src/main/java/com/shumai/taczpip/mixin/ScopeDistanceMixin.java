package com.shumai.taczpip.mixin;

import com.shumai.taczpip.client.ScopeFramebufferPrototype;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class ScopeDistanceMixin {
    // Only adjust fog for the nested world. Changing Options would rebuild the main chunk list.
    @Inject(method = {"getRenderDistance", "m_109152_"}, at = @At("RETURN"), cancellable = true, remap = false)
    private void taczpip$fog(CallbackInfoReturnable<Float> ci) {
        int limit = ScopeFramebufferPrototype.distanceLimit();
        if (limit > 0 && ci.getReturnValueF() > limit) ci.setReturnValue((float)limit);
    }
}
