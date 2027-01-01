package com.shumai.taczpip.compat;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class PipMixinPlugin implements IMixinConfigPlugin {
    private static DhAbi.Kind dh = DhAbi.Kind.NONE;
    private static boolean embeddium, oculus, buffered;
    public static boolean embeddiumReady() { return embeddium; }
    public static boolean oculusReady() { return oculus; }
    public static DhAbi.Kind dhKind() { return dh; }
    @Override public void onLoad(String mixinPackage) {
        DhAbi.Classes classes = name -> MixinService.getService().getBytecodeProvider().getClassNode(name);
        try {
            buffered = classes.read("com.tacz.guns.client.model.BedrockAttachmentModel").methods.stream()
                    .anyMatch(m -> m.name.equals("renderOcularAndDivision")
                            && m.desc.endsWith("Lnet/minecraft/client/renderer/MultiBufferSource;)V"));
        } catch (Exception | LinkageError absent) {
            buffered = false;
        }
        dh = DhAbi.detect(classes);
        embeddium = RendererAbi.embeddium(classes);
        oculus = embeddium && RendererAbi.oculus(classes);
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        // The short overload delegates to the buffered method in TaCZ 1.2.
        // Intercept only the implementation to avoid nested capture scopes.
        if (mixin.endsWith(".BedrockModelVertexReuseMixin")) return !buffered;
        if (mixin.endsWith(".BufferedModelVertexReuseMixin")) return buffered;
        if (mixin.endsWith(".ScopeTextBufferMixin")) return buffered;
        if (mixin.endsWith(".LegacyPartInvoker")) return !buffered;
        if (mixin.endsWith(".BufferedPartInvoker") || mixin.endsWith(".BufferedModelInvoker")) return buffered;
        if (mixin.endsWith(".EmbeddiumWorldRendererMixin")) return embeddium;
        if (mixin.contains(".mixin.Oculus") || mixin.endsWith(".ShaderWorldStartMixin")) return oculus;
        if (mixin.endsWith(".DhScopeBuffersMixin")) return dh == DhAbi.Kind.LEGACY;
        if (mixin.endsWith(".DhModernTaaMixin") || mixin.endsWith(".DhModernTaaSeedMixin")
                || mixin.endsWith(".DhModernJitterMixin")) return dh == DhAbi.Kind.MODERN;
        return true;
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
