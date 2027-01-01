package com.shumai.taczpip.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = BedrockModel.class, remap = false)
public interface BufferedModelInvoker {
    @org.spongepowered.asm.mixin.gen.Accessor(value = "delegateRenderers", remap = false)
    java.util.List<com.tacz.guns.client.model.IFunctionalRenderer> taczpip$delegates();

    @Invoker(value = "render", remap = false)
    void taczpip$renderBody(PoseStack pose, ItemDisplayContext context, RenderType type, int light, int overlay,
                            float r, float g, float b, float a, MultiBufferSource buffers);
}
