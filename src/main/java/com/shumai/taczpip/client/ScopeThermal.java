package com.shumai.taczpip.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.world.item.ItemStack;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** TaCZ 1.2 owns the entity mask and depth test. Keep its PiP target separate
 * from the main camera, including frames where PiP reuses the last world image. */
final class ScopeThermal {
    private record Api(Method enabled, Method begin, Method ready, Field target,
                       Method lens, Method vision) {}

    private static Api detect() {
        try {
            var renderer = Class.forName("com.tacz.guns.client.renderer.scope.ScopeThermalRenderer");
            var target = renderer.getDeclaredField("target");
            if (target.getType() != TextureTarget.class || !target.trySetAccessible()) return null;
            var lens = Class.forName("com.tacz.guns.client.resource.index.ClientAttachmentIndex")
                    .getMethod("getScopeLens");
            return new Api(renderer.getMethod("enabled"), renderer.getMethod("beginFrame"),
                    renderer.getMethod("isReady", int.class, int.class), target,
                    lens, lens.getReturnType().getMethod("getVisionMode"));
        } catch (ReflectiveOperationException | LinkageError absent) {
            return null; // TaCZ 1.1.8
        }
    }

    private static final Api API = detect();
    private static TextureTarget mask;
    private static int mode;

    static int requested(IGun gun, ItemStack stack) {
        if (API == null || gun == null) return 0;
        try {
            if (!(boolean)API.enabled.invoke(null)) return 0;
            var id = gun.getAttachmentId(stack, AttachmentType.SCOPE);
            if (DefaultAssets.isEmptyAttachmentId(id)) id = gun.getBuiltInAttachmentId(stack, AttachmentType.SCOPE);
            var index = TimelessAPI.getClientAttachmentIndex(id).orElse(null);
            if (index == null) return 0;
            var config = API.lens.invoke(index);
            if (config == null) return 0;
            return switch (String.valueOf(API.vision.invoke(config))) {
                case "THERMAL_WHITE_HOT" -> 1;
                case "THERMAL_BLACK_HOT" -> 2;
                case "THERMAL_IRONBOW" -> 3;
                default -> 0;
            };
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    static void capture(int requested, int width, int height, Runnable render) {
        mode = 0;
        if (requested == 0) {
            render.run();
            return;
        }
        try {
            Object main = API.target.get(null);
            API.target.set(null, mask);
            try {
                API.begin.invoke(null);
                render.run();
                if ((boolean)API.ready.invoke(null, width, height)) mode = requested;
            } finally {
                mask = (TextureTarget)API.target.get(null);
                API.target.set(null, main);
                API.begin.invoke(null);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("TaCZ thermal capture failed", e);
        }
    }

    static int mode() { return mask == null ? 0 : mode; }
    static int texture() { return mask.getColorTextureId(); }
    static void release() {
        if (mask != null) mask.destroyBuffers();
        mask = null;
        mode = 0;
    }
}
