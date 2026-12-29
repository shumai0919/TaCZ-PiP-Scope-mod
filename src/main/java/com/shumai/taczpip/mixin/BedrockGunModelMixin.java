package com.shumai.taczpip.mixin;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.shumai.taczpip.PrototypeConfig;
import com.shumai.taczpip.client.OpticsPolicy;
import com.shumai.taczpip.client.ScopeFramebufferPrototype;
import com.shumai.taczpip.client.ScopeLensComposite;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.BedrockAnimatedModel;
import com.tacz.guns.client.resource.pojo.model.BedrockModelPOJO;
import com.tacz.guns.client.resource.pojo.model.BedrockVersion;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BedrockGunModel.class, remap = false)
public abstract class BedrockGunModelMixin extends BedrockAnimatedModel {
    protected BedrockGunModelMixin(BedrockModelPOJO pojo, BedrockVersion version) { super(pojo, version); }

    private static final String PREFIX = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;II";
    private static final String LEGACY = PREFIX + ")V";
    private static final String BUFFERED = PREFIX + "FFFFLnet/minecraft/client/renderer/MultiBufferSource;)V";
    private static final String START = "Lcom/tacz/guns/api/item/IGun;getIGunOrNull(Lnet/minecraft/world/item/ItemStack;)Lcom/tacz/guns/api/item/IGun;";
    private static final String END = "Lcom/tacz/guns/util/RenderHelper;disableItemEntityStencilTest()V";

    // In 1.2 the six-argument entry point delegates. Hook only the actual draw.
    @Group(name = "taczpipAim", min = 1, max = 1)
    @Inject(method = LEGACY, at = @At(value = "INVOKE", target = START), require = 0)
    private void taczpip$aim(PoseStack pose, ItemStack gun, ItemDisplayContext context,
                             RenderType type, int light, int overlay, CallbackInfo ci) {
        taczpip$measure(pose, context);
    }

    @Unique
    private void taczpip$measure(PoseStack pose, ItemDisplayContext context) {
        if (!context.firstPerson() || !ScopeFramebufferPrototype.hasLensFrame()) return;
        var path = ((BedrockGunModel)(Object)this).getMuzzleFlashPosPath();
        ScopeLensComposite.setMuzzle(pose, path);
    }

    @Group(name = "taczpipAim", min = 1, max = 1)
    @Inject(method = BUFFERED, at = @At(value = "INVOKE", target = START), require = 0)
    private void taczpip$aimBuffered(PoseStack pose, ItemStack gun, ItemDisplayContext context,
                             RenderType type, int light, int overlay, float r, float g, float b, float a,
                             MultiBufferSource buffers, CallbackInfo ci) {
        taczpip$measure(pose, context);
    }

    // The original body pass keeps TaCZ's outside-lens stencil test. Add a
    // second body-only pass, after it but before TaCZ clears the lens stencil.
    // Calling the superclass excludes the separately rendered scope attachment
    // and avoids repeating animation/camera updates or recursive gun rendering.
    @Group(name = "taczpipBody", min = 1, max = 1)
    @Inject(method = LEGACY, at = @At(value = "INVOKE", target = END), require = 0)
    private void taczpip$keepVisibleGun(PoseStack pose, ItemStack gun, ItemDisplayContext context,
                                     RenderType type, int light, int overlay, CallbackInfo ci) {
        taczpip$foreground(pose, context, type, light, overlay, 1, 1, 1, 1, null);
    }

    @Group(name = "taczpipBody", min = 1, max = 1)
    @Inject(method = BUFFERED, at = @At(value = "INVOKE", target = END), require = 0)
    private void taczpip$keepVisibleGunBuffered(PoseStack pose, ItemStack gun, ItemDisplayContext context,
                                       RenderType type, int light, int overlay, float r, float g, float b, float a,
                                       MultiBufferSource buffers, CallbackInfo ci) {
        taczpip$foreground(pose, context, type, light, overlay, r, g, b, a, buffers);
    }

    @Unique
    private void taczpip$foreground(PoseStack pose, ItemDisplayContext context, RenderType type, int light,
                                    int overlay, float r, float g, float b, float a, MultiBufferSource buffers) {
        if (context.firstPerson() && com.shumai.taczpip.client.OculusCompat.shadersActive()
                && !com.shumai.taczpip.client.ShaderLensLate.isDrawing()) {
            // Do not put magnified hand depth into the shader pack's world
            // buffers: its AO/lighting passes interpret it as scene geometry.
            PoseStack saved = new PoseStack();
            saved.last().pose().set(pose.last().pose());
            saved.last().normal().set(pose.last().normal());
            // TaCZ clears per-bone sway/reload transforms after the normal hand pass.
            // A PoseStack copy alone cannot preserve those independent model transforms.
            var bones = new com.shumai.taczpip.client.GunPoseSnapshot(modelMap.values().stream()
                    .map(wrapper -> wrapper.getModelRenderer()).toList());
            var gunModel = (BedrockGunModel)(Object)this;
            boolean hand = gunModel.getRenderHand();
            com.shumai.taczpip.client.ShaderLensLate.capture(() -> bones.run(() -> {
                boolean previousHand = gunModel.getRenderHand();
                try {
                    gunModel.setRenderHand(hand);
                    taczpip$foreground(saved, context, type, light, overlay, r, g, b, a, buffers);
                } finally { gunModel.setRenderHand(previousHand); }
            }));
            return;
        }
        if (context.firstPerson()) ScopeLensComposite.restoreHybridGlass();
        if (context.firstPerson() && PrototypeConfig.SHOW_GUN.get() && PrototypeConfig.LENS.get()
                && OpticsPolicy.isSupportedScopeActive() && ScopeFramebufferPrototype.hasLensFrame()
                && ScopeLensComposite.hasComposite() && OpticsPolicy.isOpticalViewSelected()) {
            var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            var sorting = RenderSystem.getVertexSorting();
            int func = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
            int ref = GL11.glGetInteger(GL11.GL_STENCIL_REF);
            int mask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK);
            try {
                float zoom = ScopeFramebufferPrototype.lensMagnification();
                RenderSystem.setProjectionMatrix(ScopeLensComposite.gunProjection(projection, zoom), sorting);
                RenderSystem.stencilFunc(GL11.GL_LESS, 127, 0xff);
                // The attachment was drawn with the unzoomed hand projection.
                // Its depth cannot occlude a body rendered with a different projection.
                com.shumai.taczpip.client.ScopeGunResolution.render(zoom,
                        () -> com.shumai.taczpip.client.VertexReuseContext.inner(
                                () -> {
                                    if (buffers == null) super.render(pose, context, type, light, overlay);
                                    else ((BufferedModelInvoker)(Object)this).taczpip$renderBody(
                                            pose, context, type, light, overlay, r, g, b, a, buffers);
                                }));
            } finally {
                RenderSystem.setProjectionMatrix(projection, sorting);
                RenderSystem.stencilFunc(func, ref, mask);
            }
        }
        // Also run when the inner body is disabled, on the auxiliary sight, or
        // before a PiP frame exists. Stencil is still intact at this injection.
        if (context.firstPerson()
                && ScopeLensComposite.hasComposite())
            ScopeLensComposite.redrawReticle();
        if (context.firstPerson()) ScopeLensComposite.softenMaskEdge();
    }
}
