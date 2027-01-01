package com.shumai.taczpip.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.shumai.taczpip.PrototypeConfig;
import com.shumai.taczpip.TaczPipScope;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.client.other.KeepingItemRenderer;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.Util;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Experimental vanilla second pass. Lens compositing belongs to Phase 6. */
@Mod.EventBusSubscriber(modid = TaczPipScope.MOD_ID, value = Dist.CLIENT)
public final class ScopeFramebufferPrototype {
    private static TextureTarget target;
    private static PoseStack worldView;
    private static final PoseStack SAVED_WORLD_VIEW = new PoseStack();
    private static boolean rendering, ready, failed, warned;
    private static float magnification;
    private static final Matrix4f lensProjection = new Matrix4f();
    static Matrix4f lensProjection() { return lensProjection; }
    private static final ZoomTransition ZOOM_TRANSITION = new ZoomTransition();
    private static String zoomContext;
    private static float handProgress = Float.NaN;

    public static void recordHandProgress(float progress) {
        if (!rendering && Float.isFinite(progress)) handProgress = Math.max(0, Math.min(1, progress));
    }

    public static float handProgress(float fallback) {
        return Float.isFinite(handProgress) ? handProgress : fallback;
    }
    private static boolean cached;
    private static final PipPerformanceRules.UpdateClock UPDATE_CLOCK = new PipPerformanceRules.UpdateClock();
    private static String cacheSettings;
    private static Object cacheLevel;
    private static PipPerformanceRules.Region region = PipPerformanceRules.region(1, 1, false);
    private static PipPerformanceRules.Region cropTarget;
    private static final java.util.Set<String> expandedOptics = new java.util.HashSet<>();
    private static int distanceLimit;

    static PipPerformanceRules.Region region() { return region; }
    public static int distanceLimit() { return rendering ? distanceLimit : 0; }

    // Lens geometry arrives after the world pass. Remember the wider projection
    // across weapon swaps, but never change the allocated size for an optic.
    static void checkCoverage(LensBounds[] bounds, EyeBoxState[] eyes) {
        if (!ready || zoomContext == null || (region.scaleX() == 1 && region.scaleY() == 1)) return;
        var window = Minecraft.getInstance().getWindow();
        for (int i = 0; i < bounds.length; i++) {
            LensBounds b = bounds[i];
            EyeBoxState eye = i < eyes.length ? eyes[i] : null;
            if (eye != null && eye.limited() && eye.radius() <= 0) continue;
            if (b != null && b.valid() && eye != null && eye.limited()) {
                // During ADS entry the off-axis glass can be much larger than
                // its open pupil. Only their intersection samples the world.
                float dx = eye.shiftX() / window.getWidth();
                float dy = eye.shiftY() / window.getHeight();
                float rx = eye.radius() / window.getWidth();
                float ry = eye.radius() / window.getHeight();
                if (b.outline().length >= 6) {
                    var center = b.eye();
                    float cx = center == null ? b.x() : center.centerX();
                    float cy = center == null ? b.y() : center.centerY();
                    dx += (b.x() - cx) * eye.visibility();
                    dy += (b.y() - cy) * eye.visibility();
                    rx = (b.rx() + 3f / window.getWidth()) * eye.visibility();
                    ry = (b.ry() + 3f / window.getHeight()) * eye.visibility();
                } else {
                    dx = dy = 0;
                }
                if (region.coversIntersection(b.x(), b.y(), b.rx(), b.ry(), .5f + dx, .5f + dy, rx, ry)) continue;
            }
            if (b == null || !b.valid() || !region.covers(b.x(), b.y(), b.rx(), b.ry())) {
                expandedOptics.add(zoomContext);
                cached = false;
                break;
            }
        }
    }

    public static void invalidateFrame() { cached = false; ready = false; }
    public static int renderWidth() { return rendering && target != null ? target.width : 0; }
    public static int renderHeight() { return rendering && target != null ? target.height : 0; }

    private ScopeFramebufferPrototype() {}

    public static boolean hasLensFrame() { return lensTarget() != null; }
    public static float lensMagnification() { return magnification; }
    public static boolean isRenderingWorld() { return rendering; }

    static boolean compatibleRenderer() {
        return Minecraft.getInstance().options.graphicsMode().get() != GraphicsStatus.FABULOUS
                && OculusCompat.allowsPip() && DhScopeContext.supported()
                && (!ModList.get().isLoaded("embeddium") || EmbeddiumCompat.supportedVersion())
                // Embeddium declares a Rubidium compatibility stub in its own JAR.
                && (!ModList.get().isLoaded("rubidium") || EmbeddiumCompat.supportedVersion())
                && !ModList.get().isLoaded("acceleratedrendering");
    }

    // A missing ADS frame must not briefly reinstate TaCZ's shrinking circle mask.
    static boolean canCompositeOrCover() {
        return !failed && !rendering && PrototypeConfig.ENABLED.get()
                && PrototypeConfig.FRAMEBUFFER.get() && compatibleRenderer();
    }

    static RenderTarget lensTarget() {
        return ready && !rendering && PrototypeConfig.FRAMEBUFFER.get()
                && PrototypeConfig.ENABLED.get() ? target : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent event) {
        if (rendering) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                && event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (OculusCompat.shadersActive()) return; // Prepared before Oculus draws the hands.
        // AFTER_LEVEL's pose stack is NOT the world view in Forge 1.20.1.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            worldView = SAVED_WORLD_VIEW;
            worldView.last().pose().set(event.getPoseStack().last().pose());
            worldView.last().normal().set(event.getPoseStack().last().normal());
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        PoseStack view = worldView;
        worldView = null;
        renderWorld(view, event.getPartialTick(), Util.getNanos(), event.getCamera(), event.getProjectionMatrix());
    }

    public static void beforeShaderWorld(PoseStack pose, float partialTick, long frameStartTime,
                                         net.minecraft.client.Camera camera, Matrix4f projection) {
        if (rendering || !OculusCompat.shadersActive()) return;
        PoseStack copy = new PoseStack();
        copy.last().pose().set(pose.last().pose());
        copy.last().normal().set(pose.last().normal());
        renderWorld(copy, partialTick, frameStartTime, camera, projection);
    }

    private static void renderWorld(PoseStack view, float partialTick, long frameStartTime,
                                    net.minecraft.client.Camera camera, Matrix4f worldProjection) {
        ready = false;
        ScopeLensComposite.clearReticle();
        float previousHand = handProgress;
        handProgress = Float.NaN;
        Minecraft mc = Minecraft.getInstance();
        boolean force = !net.minecraftforge.fml.loading.FMLEnvironment.production && Boolean.getBoolean("taczpip.shaderWorldChecks")
                && !Boolean.getBoolean("taczpip.shaderAdsChecks");
        if (failed || !PrototypeConfig.FRAMEBUFFER.get() || !PrototypeConfig.ENABLED.get()
                || mc.player == null || mc.level == null || mc.screen != null
                || !mc.options.getCameraType().isFirstPerson()
                || (!force && (!OpticsPolicy.isSupportedScopeActive() || !OpticsPolicy.isOpticalViewSelected())) || view == null) {
            resetZoom();
            return;
        }
        if (!compatibleRenderer()) {
            if (!warned) {
                LogUtils.getLogger().warn("[TaCZ Enhanced PiP Scopes] Unsupported renderer combination. Use Fast/Fancy and compatible builds of optional renderers (Embeddium 0.3.20–25 or 0.3.27–31, Oculus 1.7.0 or 1.8.0, DH 2.2.1-a or compatible 3.3.0+). AcceleratedRendering remains unsupported.");
                warned = true;
            }
            resetZoom();
            return;
        }
        float progress = force ? 1 : IClientPlayerGunOperator.fromLocalPlayer(mc.player)
                .getClientAimingProgress(partialTick);
        if (!Float.isFinite(progress) || (progress < 0.01f && !(previousHand >= 0.01f))) {
            resetZoom();
            return;
        }
        var stack = KeepingItemRenderer.getRenderer().getCurrentItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null && !force) { resetZoom(); return; }
        float zoom = force ? 4 : gun.getAimingZoom(stack);
        if (!Float.isFinite(zoom) || zoom < 1 || zoom > 100) { resetZoom(); return; }
        // Network NBT updates can replace ItemStack during a zoom change.
        // Identify the weapon/scope without its mutable zoom/ammo NBT.
        String context = force ? "shader-world-check" : mc.player.getInventory().selected + ":" + gun.getGunId(stack)
                + ":" + gun.getAttachmentId(stack, AttachmentType.SCOPE)
                + ":" + gun.getBuiltInAttachmentId(stack, AttachmentType.SCOPE);
        if (!context.equals(zoomContext)) {
            if (progress < 0.01f) { resetZoom(); return; }
            ZOOM_TRANSITION.reset();
            cached = false;
            zoomContext = context;
        }
        double smoothZoom = ZOOM_TRANSITION.update(zoom, System.nanoTime(), PrototypeConfig.ZOOM_TRANSITION_SECONDS.get());

        RenderTarget main = mc.getMainRenderTarget();
        int fullWidth = PipPerformanceRules.dimension(main.width, PrototypeConfig.PIP_RESOLUTION.get());
        int fullHeight = PipPerformanceRules.dimension(main.height, PrototypeConfig.PIP_RESOLUTION.get());
        boolean shaderPass = OculusCompat.shadersActive();
        boolean crop = PrototypeConfig.PIP_CROP.get() && !force;
        var base = PipPerformanceRules.region(fullWidth, fullHeight, crop);
        if (!base.equals(cropTarget) || cacheLevel != mc.level) {
            cropTarget = base;
            expandedOptics.clear();
        }
        var nextRegion = expandedOptics.contains(context) ? base.expanded() : base;
        if (!region.equals(nextRegion)) cached = false;
        region = nextRegion;
        int width = region.width(), height = region.height();
        distanceLimit = PipPerformanceRules.distanceLimit(PrototypeConfig.PIP_DISTANCE.get(),
                mc.options.getEffectiveRenderDistance(), DhScopeContext.loaded());
        int thermal = ScopeThermal.requested(gun, stack);
        String settings = thermal + ":" + main.width + ":" + main.height + ":" + width + ":" + height + ":" + shaderPass
                + ":" + fullWidth + ":" + fullHeight + ":" + distanceLimit + ":" + PrototypeConfig.PIP_SHADOWS.get()
                + ":" + PrototypeConfig.PIP_MAX_FPS.get() + ":" + PrototypeConfig.PIP_ENTITIES.get()
                + ":" + PrototypeConfig.PIP_BLOCK_ENTITIES.get() + ":" + PrototypeConfig.PIP_PARTICLES.get();
        if (!settings.equals(cacheSettings) || cacheLevel != mc.level) cached = false;
        if (cacheLevel != mc.level) DhTemporalState.invalidate();
        cacheSettings = settings;
        cacheLevel = mc.level;
        long now = System.nanoTime();
        if (!UPDATE_CLOCK.poll(cached, now, PrototypeConfig.PIP_MAX_FPS.get())) {
            ready = true; // Only reuse the world image, never the current-frame lens mask/foreground.
            return;
        }
        cached = false;
        // Moving away from the eyepiece limits the visible area, not optical power.
        magnification = (float) smoothZoom;
        lensProjection.set(worldProjection);
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        Matrix3f inverseView = new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
        PostChain outlines = mc.levelRenderer.entityEffect;
        // DH 3.3's shader-off pass uses reverse Z and sets glClearDepth(0).
        // Its GLState restores the depth function, but not the clear value.
        // GameRenderer clears depth again before drawing the hand: leaking zero
        // rejects the gun on PiP-update frames (cached-image frames are unaffected).
        // Capture before TextureTarget allocation/resize, which can also change it.
        double depthClearValue = org.lwjgl.opengl.GL11.glGetDouble(org.lwjgl.opengl.GL11.GL_DEPTH_CLEAR_VALUE);
        var mainFrustum = mc.levelRenderer.cullingFrustum;
        // Only the early shader pass can rebuild visibility before the main view.
        // Late vanilla passes must retain the main chunk list.
        float cullX = PipPerformanceRules.cullScale(magnification, region.scaleX());
        float cullY = PipPerformanceRules.cullScale(magnification, region.scaleY());
        boolean narrow = shaderPass && crop && mainFrustum != null && !EmbeddiumCompat.acediumActive()
                && (cullX > 1 || cullY > 1);
        Matrix4f scopeProjection = new Matrix4f().scaling(magnification * region.scaleX(), magnification * region.scaleY(), 1)
                .mul(worldProjection);
        if (distanceLimit > 0) {
            // Remap clip depth only. The near plane stays at -w even with view bob.
            float far = mc.gameRenderer.getDepthFar();
            if (far > distanceLimit) {
                float a = (1f - .05f / far) / (1f - .05f / distanceLimit);
                scopeProjection = new Matrix4f().m22(a).m32(a - 1f).mul(scopeProjection);
            }
        }
        // DH's own AA setting controls TAA; shader packs retain their own AA path.
        DhTemporalState.prepare(!shaderPass,
                context + ":" + settings + ":" + scopeProjection.m00() + ":" + scopeProjection.m11(), now);
        rendering = true;
        RenderSystem.getModelViewStack().pushPose();
        try {
            // Oculus uses the swapped main target for its own color/depth sizes.
            // Fabulous auxiliary targets remain unsupported (see compatibleRenderer).
            if (target == null) {
                target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            } else if (target.width != width || target.height != height) {
                // Oculus' normal resize path does not rebuild every DH attachment
                // and shader history target. Destroy the scope pipeline BEFORE its
                // textures are replaced, preventing stale/recycled GL texture IDs.
                // Only resolution or crop setting changes can reach this path.
                if (shaderPass) ShaderScopeContext.release();
                target.resize(width, height, Minecraft.ON_OSX);
            }
            target.setFilterMode(org.lwjgl.opengl.GL11.GL_LINEAR);
            mc.mainRenderTarget = target;
            if (shaderPass) target.enableStencil();
            mc.levelRenderer.entityEffect = null; // Do not overwrite main-view glow texture.
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(scopeProjection, sorting);
            // Do not call GameRenderer.renderLevel: that would repeat camera/recoil,
            // picking, FOV events, and hand rendering. Reuse the already-updated camera.
            try (var dhContext = DhScopeContext.enter();
                 var shaderContext = shaderPass ? ShaderScopeContext.enter() : null) {
                // Oculus derives frameTimeCounter from this timestamp. Reuse the main
                // frame's GLFW-based clock; System.nanoTime() has a different origin.
                if (narrow) {
                    // Keep the original near/far planes, including DH's join distance.
                    Matrix4f culling = new Matrix4f().scaling(cullX, cullY, 1f).mul(worldProjection);
                    mc.levelRenderer.prepareCullFrustum(view, camera.getPosition(), culling);
                    ShaderScopeContext.refreshTerrain();
                }
                Matrix4f pipProjection = scopeProjection;
                ScopeThermal.capture(thermal, width, height, () ->
                        mc.levelRenderer.renderLevel(view, partialTick, frameStartTime, false,
                                camera, mc.gameRenderer, mc.gameRenderer.lightTexture(), pipProjection));
            }
            ready = true;
            cached = true;
        } catch (RuntimeException exception) {
            failed = true;
            LogUtils.getLogger().error("[TaCZ Enhanced PiP Scopes] PiP disabled until reconnect after render failure", exception);
        } finally {
            if (narrow) mc.levelRenderer.cullingFrustum = mainFrustum;
            RenderSystem.clearDepth(depthClearValue);
            mc.mainRenderTarget = main;
            mc.levelRenderer.entityEffect = outlines;
            main.bindWrite(true);
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.setInverseViewRotationMatrix(inverseView);
            RenderSystem.getModelViewStack().popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            rendering = false;
        }
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ScopeSizeController.reset();
        ShaderScopeContext.release();
        try { DhScopeBuffers.releaseAll(); }
        finally { DhModernState.releaseAll(); }
        ScopeGunResolution.release();
        ScopeThermal.release();
        ScopeLensComposite.clearReticle();
        resetZoom();
        ReticleRenderType.clearCache();
        ready = false;
        failed = false;
        warned = false;
        worldView = null;
        cacheLevel = null;
        expandedOptics.clear();
        cropTarget = null;
        cacheSettings = null;
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
    }

    private static void resetZoom() {
        handProgress = Float.NaN;
        DhTemporalState.invalidate();
        invalidateFrame();
        ZOOM_TRANSITION.reset();
        zoomContext = null;
    }
}
