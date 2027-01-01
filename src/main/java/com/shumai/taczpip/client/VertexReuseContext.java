package com.shumai.taczpip.client;

import com.shumai.taczpip.PrototypeConfig;
import com.shumai.taczpip.TaczPipScope;
import com.tacz.guns.client.model.BedrockGunModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.ArrayDeque;

/** Reuse first-person gun vertices only within the current render frame. */
@Mod.EventBusSubscriber(modid = TaczPipScope.MOD_ID, value = Dist.CLIENT)
public final class VertexReuseContext {
    private static final ArrayDeque<Entry> scopes = new ArrayDeque<>();
    private static final Entry NONE = new Entry(null, false);
    private static boolean inner;
    private static long frame;
    static GunClip clip;
    record Entry(Object owner, boolean replay) {}
    private VertexReuseContext() {}
    public static void begin(Object model, ItemDisplayContext context) {
        boolean eligible = model instanceof BedrockGunModel && context.firstPerson()
                && !ScopeFramebufferPrototype.isRenderingWorld()
                && PrototypeConfig.SHOW_GUN.get() && PrototypeConfig.LENS.get()
                && ScopeFramebufferPrototype.hasLensFrame()
                && OpticsPolicy.isSupportedScopeActive() && OpticsPolicy.isOpticalViewSelected();
        scopes.push(eligible ? new Entry(model, inner) : NONE);
    }
    public static void end() { if (!scopes.isEmpty()) scopes.pop(); }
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
            clip = null;
            scopes.clear(); // Also bounds recovery after an exceptional render.
            inner = false;
        }
    }
}
