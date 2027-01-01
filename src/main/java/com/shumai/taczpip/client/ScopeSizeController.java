package com.shumai.taczpip.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.shumai.taczpip.PrototypeConfig;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.other.KeepingItemRenderer;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor;
import net.minecraft.resources.ResourceLocation;

/** One stable measurement per weapon, optic and sight position. */
public final class ScopeSizeController {
    private record Key(ResourceLocation gun, ResourceLocation scope, int view) {}
    private static Key current;
    private static float height;
    private static long acquired;

    private ScopeSizeController() {}

    private static Key key() {
        var stack = KeepingItemRenderer.getRenderer().getCurrentItem();
        var gun = IGun.getIGunOrNull(stack);
        if (gun == null) return null;
        var id = gun.getAttachmentId(stack, AttachmentType.SCOPE);
        if (DefaultAssets.isEmptyAttachmentId(id)) id = gun.getBuiltInAttachmentId(stack, AttachmentType.SCOPE);
        var index = TimelessAPI.getClientAttachmentIndex(id).orElse(null);
        if (index == null) return null;
        var views = index.getViews();
        int stage = AttachmentItemDataAccessor.getZoomNumberFromTag(gun.getAttachmentTag(stack, AttachmentType.SCOPE));
        if (views == null || views.length == 0 || stage < 0) return null;
        return new Key(gun.getGunId(stack), id, views[stage % views.length]);
    }

    public static void reset() {
        current = null;
        height = 0;
    }

    static void observe(LensBounds[] bounds, float progress) {
        if (!PrototypeConfig.FIT_SMALL_SCOPES.get() || progress < .85f || !OpticsPolicy.isOpticalViewSelected()) return;
        var key = key();
        if (key == null || key.equals(current)) return;
        LensBounds closest = null;
        double best = Double.POSITIVE_INFINITY;
        for (var lens : bounds) {
            if (!lens.valid() || lens.facing() < .9f) continue;
            double distance = Math.hypot(lens.x() - .5, lens.y() - .5);
            if (distance <= Math.max(lens.rx(), lens.ry()) && distance < best) {
                closest = lens;
                best = distance;
            }
        }
        if (closest == null) return;
        // Remove the hand projection's existing scale. Never measure the
        // changing shadow or feed a magnified diameter back into the next frame.
        float measured = 2 * closest.ry() / Math.abs(RenderSystem.getProjectionMatrix().m11());
        if (!(measured > 0 && Float.isFinite(measured))) return;
        height = measured;
        current = key;
        acquired = System.nanoTime();
    }

    public static float endpoint(float fov) {
        if (current == null || !current.equals(key())) return fov;
        float target = FovRules.fitLens(fov, height, PrototypeConfig.MIN_LENS_HEIGHT.get());
        float t = Math.min(1f, (System.nanoTime() - acquired) / 150_000_000f);
        return fov + (target - fov) * t * t * (3 - 2 * t);
    }
}
