package com.shumai.taczpip.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = BedrockAttachmentModel.class, remap = false)
public interface BufferedPartInvoker {
    @Invoker(value = "renderTempPart", remap = false)
    void taczpip$part(PoseStack pose, ItemDisplayContext context, RenderType type,
                       int light, int overlay, List<BedrockPart> path, MultiBufferSource buffers);
}
