package com.shumai.taczpip.mixin;

import com.shumai.taczpip.client.ScopeLensComposite;
import com.shumai.taczpip.client.ShaderLensLate;
import com.shumai.taczpip.client.ReticleRenderType;
import com.shumai.taczpip.client.OpticalModel;
import com.shumai.taczpip.client.LensStencilRules;
import com.shumai.taczpip.client.ReticleBackgroundFilter;
import com.shumai.taczpip.client.ActiveLensRules;
import com.shumai.taczpip.client.OpticsPolicy;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.injection.Group;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import org.lwjgl.opengl.GL11;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// All named targets belong to TaCZ or RenderSystem, not obfuscated Minecraft members.
@Mixin(value = BedrockAttachmentModel.class, remap = false)
public abstract class BedrockAttachmentModelMixin implements OpticalModel {
    @Shadow public abstract boolean isScope();
    @Shadow public abstract boolean isSight();
    @Shadow protected List<List<BedrockPart>> divisionNodePaths;
    @Shadow protected List<List<BedrockPart>> ocularNodePaths;
    @Shadow protected List<BedrockPart> ocularRingPath;
    @Shadow protected List<Boolean> isScopeOcular;
    @Shadow public abstract List<BedrockPart> getScopeViewPath(int view);
    @Unique private final PoseStack taczpip$measurePose = new PoseStack();
    @Unique private double[] taczpip$lensX = new double[0];
    @Unique private double[] taczpip$lensY = new double[0];
    @Unique private boolean[] taczpip$opticalFlags = new boolean[0];
    @Unique private Boolean taczpip$nativeHud;

    @Override
    public boolean taczpip$nativeHud() {
        if(taczpip$nativeHud!=null) return taczpip$nativeHud;
        boolean found=false;
        if(isScope()) for(int i=0;i<ocularNodePaths.size() && i<127;i++) {
            if(!LensStencilRules.optical(isSight(),isScopeOcular,i)) continue;
            var path=ocularNodePaths.get(i);
            if(path.isEmpty()) continue;
            var root=path.get(path.size()-1);
            var ring = ocularRingPath == null || ocularRingPath.isEmpty() ? null
                    : ocularRingPath.get(ocularRingPath.size()-1);
            if(com.shumai.taczpip.client.HudOpticRules.useNativeHud(root,ring,
                            p->p.children,p->!p.cubes.isEmpty(),p->p.illuminated)) found=true;
        }
        taczpip$nativeHud=found;
        return found;
    }

    @Override
    public boolean taczpip$isOpticalView(int view) {
        if(taczpip$nativeHud()) return false;
        if (!isSight()) return taczpip$hasOpticalLens();
        var eye = getScopeViewPath(view);
        if (eye == null || eye.isEmpty()) return false;
        PoseStack eyePose = taczpip$measurePose;
        eyePose.setIdentity();
        for (var part : eye) part.translateAndRotateAndScale(eyePose);
        double eyeX = eyePose.last().pose().m30(), eyeY = eyePose.last().pose().m31();
        int count = Math.min(ocularNodePaths.size(), isScopeOcular.size());
        if (taczpip$lensX.length != count) {
            taczpip$lensX = new double[count]; taczpip$lensY = new double[count];
            taczpip$opticalFlags = new boolean[count];
        }
        double[] x = taczpip$lensX, y = taczpip$lensY;
        boolean[] optical = taczpip$opticalFlags;
        for (int i = 0; i < count; i++) {
            PoseStack lensPose = taczpip$measurePose;
            lensPose.setIdentity();
            for (var part : ocularNodePaths.get(i)) part.translateAndRotateAndScale(lensPose);
            x[i] = lensPose.last().pose().m30();
            y[i] = lensPose.last().pose().m31();
            optical[i] = Boolean.TRUE.equals(isScopeOcular.get(i));
        }
        return ActiveLensRules.optical(eyeX, eyeY, x, y, optical);
    }
    @Override
    public boolean taczpip$hasOpticalLens() {
        if (!isScope() || taczpip$nativeHud()) return false;
        for (int i = 0; i < ocularNodePaths.size() && i < 127; i++) {
            if (LensStencilRules.optical(isSight(), isScopeOcular, i)) return true;
        }
        return false;
    }
    private static final String OCULAR = "renderOcularAndDivision(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/client/renderer/RenderType;IIZ";

    // Replace the complete optical mask/reticle pass. Previously the original
    // black ocular draw still ran after our stencil promotion/composite.
    @Group(name = "taczpipLens", min = 1, max = 1)
    @Inject(method = OCULAR + ")V", at = @At("HEAD"), cancellable = true, require = 0)
    private void taczpip$drawLens(PoseStack pose, ItemDisplayContext context, RenderType type,
                                 int light, int overlay, boolean selective, CallbackInfo ci) {
        taczpip$composite(pose, context, type, light, overlay, selective, null, ci);
    }

    @Group(name = "taczpipLens", min = 1, max = 1)
    @Inject(method = OCULAR + "Lnet/minecraft/client/renderer/MultiBufferSource;)V", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void taczpip$drawLensBuffered(PoseStack pose, ItemDisplayContext context, RenderType type,
                                         int light, int overlay, boolean selective, MultiBufferSource buffers, CallbackInfo ci) {
        taczpip$composite(pose, context, type, light, overlay, selective, buffers, ci);
    }

    @Unique
    private void taczpip$composite(PoseStack pose, ItemDisplayContext context, RenderType type,
                                    int light, int overlay, boolean selective, MultiBufferSource buffers, CallbackInfo ci) {
        if (isScope() && taczpip$hasOpticalLens() && ScopeLensComposite.available()) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            float progress = com.shumai.taczpip.client.ScopeFramebufferPrototype.handProgress(
                    com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(mc.player)
                            .getClientAimingProgress(mc.getFrameTime()));
            int[] indices = LensStencilRules.indices(selective, isScopeOcular, ocularNodePaths.size());
            var eyes = new com.shumai.taczpip.client.EyeBoxState[indices.length];
            var bounds = new com.shumai.taczpip.client.LensBounds[indices.length];
            for (int i = 0; i < indices.length; i++) {
                int node=indices[i]-1;
                var divisionPath=node<divisionNodePaths.size() ? divisionNodePaths.get(node) : java.util.List.<BedrockPart>of();
                float[] shape=divisionPath.isEmpty() ? new float[0]
                        : com.shumai.taczpip.client.ReticleTexture.openingShape(OpticsPolicy.scopeTexture(this),
                            divisionPath.get(divisionPath.size()-1),context);
                bounds[i] = com.shumai.taczpip.client.EyeBoxMeasure.shaped(pose, context,
                        ocularNodePaths.get(node), OpticsPolicy.scopeTexture(this),shape);
                eyes[i] = com.shumai.taczpip.client.EyeBoxState.measure(bounds[i],progress,
                        mc.getWindow().getWidth(), mc.getWindow().getHeight());
            }
            ScopeLensComposite.setEyeBox(eyes);
            ScopeLensComposite.setAimingProgress(progress);
            ScopeLensComposite.setLensBounds(bounds);
            ScopeLensComposite.draw(indices);
            PoseStack saved = new PoseStack();
            saved.last().pose().set(pose.last().pose());
            saved.last().normal().set(pose.last().normal());
            var reticleTexture = OpticsPolicy.scopeTexture(this);
            // TaCZ 1.2 queues scope_body displays before this hook. The late
            // Oculus composite would otherwise paint over them.
            var queue = buffers == null ? null : ((BufferedModelInvoker)(Object)this).taczpip$delegates();
            var displays = queue == null || indices.length == 0 || !OpticsPolicy.isOpticalViewSelected()
                    ? List.<com.tacz.guns.client.model.IFunctionalRenderer>of() : List.copyOf(queue);
            if (!displays.isEmpty()) queue.clear();
            ScopeLensComposite.setReticle(() -> {
                boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
                boolean writeDepth = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
                int func = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
                int ref = GL11.glGetInteger(GL11.GL_STENCIL_REF);
                int mask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK);
                try {
                    RenderSystem.disableDepthTest();
                    RenderSystem.depthMask(false);
                    for (int i = 0; i < Math.min(ocularNodePaths.size(), divisionNodePaths.size()) && i < 127; i++) {
                        boolean optical = LensStencilRules.optical(selective, isScopeOcular, i);
                        if (optical && !OpticsPolicy.isOpticalViewSelected()) continue;
                        RenderSystem.stencilFunc(GL11.GL_EQUAL, LensStencilRules.reticleReference(optical, i), 0xff);
                        var path = divisionNodePaths.get(i);
                        var filtered = optical && !path.isEmpty() ? com.shumai.taczpip.client.ReticleTexture.get(
                                reticleTexture, path.get(path.size()-1), context) : null;
                        Runnable draw = () -> {
                            var layer = ReticleRenderType.overlay(type, filtered);
                            if (buffers == null) ((LegacyPartInvoker)(Object)this).taczpip$part(saved, context, layer, light, overlay, path);
                            else {
                                // Division nodes can enqueue range text and impact prediction.
                                // Flush only this draw's callbacks, under its projection and stencil.
                                var pending = ((BufferedModelInvoker)(Object)this).taczpip$delegates();
                                int start = pending.size();
                                var immediate = ShaderLensLate.isDrawing() && optical && !path.isEmpty()
                                        && taczpip$hasDisplay(path.get(path.size()-1))
                                        ? ShaderLensLate.overlayBuffers() : null;
                                var source = immediate != null ? immediate : buffers;
                                try {
                                    ((BufferedPartInvoker)(Object)this).taczpip$part(saved, context, layer, light, overlay, path, source);
                                    if (immediate != null) immediate.endBatch();
                                    if (pending.size() > start) {
                                        taczpip$drawDisplays(pending.subList(start, pending.size()),
                                                saved, context, light, overlay, source, layer);
                                    }
                                } finally {
                                    if (pending.size() > start) pending.subList(start, pending.size()).clear();
                                }
                            }
                        };
                        if (optical && !path.isEmpty()) {
                            var division=path.get(path.size()-1);
                            ScopeLensComposite.drawAlignedReticle(i, reticleTexture, () ->
                                    ReticleBackgroundFilter.render(division, () ->
                                            com.shumai.taczpip.client.ReticleTexture.render(reticleTexture,division,draw)));
                        } else {
                            draw.run();
                        }
                    }
                    // Body-mounted readouts use the hand projection, after all reticle panels.
                    if (!displays.isEmpty()) {
                        RenderSystem.stencilFunc(GL11.GL_LESS, 127, 0xff);
                        taczpip$drawDisplays(displays, saved, context, light, overlay, ShaderLensLate.overlayBuffers(), type);
                    }
                } finally {
                    RenderSystem.stencilFunc(func, ref, mask);
                    RenderSystem.depthMask(writeDepth);
                    if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
                }
            });
            ci.cancel();
        }
    }

    @Unique
    private static boolean taczpip$hasDisplay(BedrockPart part) {
        if (part instanceof com.tacz.guns.client.model.FunctionalBedrockPart) return true;
        for (var child : part.children) if (taczpip$hasDisplay(child)) return true;
        return false;
    }

    @Unique
    private static void taczpip$drawDisplays(List<com.tacz.guns.client.model.IFunctionalRenderer> displays,
            PoseStack pose, ItemDisplayContext context, int light, int overlay,
            MultiBufferSource buffers, RenderType type) {
        // Font layers re-enable depth testing. Keep them in front of the gun
        // while preserving the active optical stencil and the caller's range.
        double[] range = new double[2];
        GL11.glGetDoublev(GL11.GL_DEPTH_RANGE, range);
        try {
            GL11.glDepthRange(0, 0);
            ShaderLensLate.replayDisplays(() -> {
                for (var display : displays)
                    display.render(pose, buffers.getBuffer(type), context, light, overlay);
            });
        } finally {
            GL11.glDepthRange(range[0], range[1]);
        }
    }
}
