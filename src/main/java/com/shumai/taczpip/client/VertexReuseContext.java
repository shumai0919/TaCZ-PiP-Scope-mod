package com.shumai.taczpip.client;

import com.shumai.taczpip.PrototypeConfig;
import com.shumai.taczpip.TaczPipScope;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.Files;
import java.util.ArrayDeque;

/** Experimental, render-thread-only cache scope. Never reuses across frames. */
@Mod.EventBusSubscriber(modid = TaczPipScope.MOD_ID, value = Dist.CLIENT)
public final class VertexReuseContext {
    public static final boolean ENABLED = Files.isRegularFile(FMLPaths.CONFIGDIR.get().resolve("taczpip-vertex-reuse.enabled"));
    private static final ArrayDeque<Entry> scopes = new ArrayDeque<>();
    private static final Entry NONE = new Entry(null, false);
    private static boolean inner;
    private static long frame;
    record Entry(Object owner, boolean replay) {}
    private VertexReuseContext() {}
    public static void begin(Object model, ItemDisplayContext context) {
        if (!ENABLED) return;
        boolean eligible = model instanceof BedrockGunModel && context.firstPerson()
                && !ScopeFramebufferPrototype.isRenderingWorld()
                && PrototypeConfig.SHOW_GUN.get() && PrototypeConfig.LENS.get()
                && ScopeFramebufferPrototype.hasLensFrame() && OculusCompat.shadersActive()
                && OpticsPolicy.isSupportedScopeActive() && OpticsPolicy.isOpticalViewSelected();
        scopes.push(eligible ? new Entry(model, inner) : NONE);
    }
    public static void end() { if (ENABLED && !scopes.isEmpty()) scopes.pop(); }
    static Entry current() { return scopes.peek(); }
    public static boolean eligible() { return current() != null && current().owner() != null; }
    static long frame() { return frame; }
    public static boolean isInner() { return inner; }
    public static void inner(Runnable draw) {
        boolean previous = inner;
        try { inner = true; draw.run(); }
        finally { inner = previous; }
    }
    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            frame++;
            scopes.clear(); // Also bounds recovery after an exceptional render.
            inner = false;
        }
    }
}
