package com.shumai.taczpip.client;

import net.minecraftforge.fml.ModList;
import com.shumai.taczpip.compat.PipMixinPlugin;
import com.shumai.taczpip.compat.RendererAbi;

/** Deliberately version-gated: other renderers/versions need their own validation. */
public final class EmbeddiumCompat {
    private EmbeddiumCompat() {}

    private static final class Acedium {
        static final java.lang.reflect.Field ENABLED = findEnabled();
        private static java.lang.reflect.Field findEnabled() {
            if (!ModList.get().getModContainerById("acedium")
                    .map(mod -> "0.2.7-beta".equals(mod.getModInfo().getVersion().toString())).orElse(false))
                return null;
            try {
                var field = Class.forName("me.cortex.nvidium.Nvidium", false,
                        EmbeddiumCompat.class.getClassLoader()).getField("IS_ENABLED");
                return field.getType() == boolean.class && java.lang.reflect.Modifier.isStatic(field.getModifiers())
                        ? field : null;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }
    }

    // Acedium changes this flag when the world renderer is rebuilt.
    public static boolean acediumActive() {
        try {
            return Acedium.ENABLED != null && Acedium.ENABLED.getBoolean(null);
        } catch (IllegalAccessException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean supportedVersion() {
        return PipMixinPlugin.embeddiumReady() && ModList.get().getModContainerById("embeddium")
                .map(mod -> RendererAbi.embeddiumVersion(mod.getModInfo().getVersion().toString()))
                .orElse(false);
    }

    public static boolean reuseMainTerrain() {
        // Shader scopes run BEFORE the main view, and have their own shadow pass.
        // They must build terrain normally; the vanilla late pass can reuse it.
        return ScopeFramebufferPrototype.isRenderingWorld() && supportedVersion()
                && !OculusCompat.shadersActive() && (!DhScopeContext.loaded() || acediumActive());
    }
}
