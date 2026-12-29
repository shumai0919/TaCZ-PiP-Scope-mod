package com.shumai.taczpip.compat;

import org.objectweb.asm.tree.ClassNode;
import static org.objectweb.asm.Opcodes.*;

/** Inspect optional hooks without loading renderer classes or initializing GL. */
public final class RendererAbi {
    private static final String SODIUM = "me/jellysquid/mods/sodium/client/";
    private static final String IRIS = "net/irisshaders/iris/";
    private RendererAbi() {}

    public static boolean embeddiumVersion(String version) {
        return switch (version) {
            case "0.3.20+mc1.20.1", "0.3.21+mc1.20.1", "0.3.22+mc1.20.1",
                 "0.3.23+mc1.20.1", "0.3.24+mc1.20.1", "0.3.25+mc1.20.1",
                 "0.3.27+mc1.20.1", "0.3.28+mc1.20.1", "0.3.29+mc1.20.1",
                 "0.3.30+mc1.20.1", "0.3.31+mc1.20.1" -> true;
            default -> false;
        };
    }

    public static boolean oculusVersion(String version) {
        return "1.7.0".equals(version) || "1.8.0".equals(version);
    }

    public static boolean embeddium(DhAbi.Classes classes) {
        try {
            String type = SODIUM + "render/SodiumWorldRenderer";
            ClassNode renderer = classes.read(type.replace('/', '.'));
            method(renderer, "setupTerrain", "(Lnet/minecraft/client/Camera;L" + SODIUM
                    + "render/viewport/Viewport;IZZ)V", false);
            method(renderer, "instanceNullable", "()L" + type + ";", true);
            method(renderer, "scheduleTerrainUpdate", "()V", false);
            return true;
        } catch (Exception | LinkageError unsupported) { return false; }
    }

    public static boolean oculus(DhAbi.Classes classes) {
        try {
            String manager = "L" + IRIS + "pipeline/PipelineManager;";
            ClassNode iris = iris(classes, "Iris");
            method(iris, "getPipelineManager", "()" + manager, true);
            field(iris, "pipelineManager", manager, ACC_STATIC, ACC_FINAL);
            ClassNode pipeline = iris(classes, "pipeline/PipelineManager");
            field(pipeline, "pipelineFactory", "Ljava/util/function/Function;", 0, ACC_STATIC);
            method(pipeline, "<init>", "(Ljava/util/function/Function;)V", false);
            method(pipeline, "destroyPipeline", "()V", false);
            method(iris(classes, "pipeline/IrisRenderingPipeline"), "finalizeLevelRendering", "()V", false);
            ClassNode hand = iris(classes, "pathways/HandRenderer");
            String draw = "(Lcom/mojang/blaze3d/vertex/PoseStack;FLnet/minecraft/client/Camera;"
                    + "Lnet/minecraft/client/renderer/GameRenderer;L" + IRIS + "pipeline/WorldRenderingPipeline;)V";
            method(hand, "renderSolid", draw, false);
            method(hand, "renderTranslucent", draw, false);
            ClassNode programs = iris(classes, "compat/sodium/impl/shader_overrides/IrisChunkProgramOverrides");
            method(programs, "<init>", "()V", false);
            method(programs, "deleteShaders", "()V", false);
            method(programs, "getProgramOverride", "(L" + SODIUM + "render/chunk/terrain/TerrainRenderPass;L"
                    + SODIUM + "render/chunk/vertex/format/ChunkVertexType;)L" + SODIUM + "gl/shader/GlProgram;", false);
            ClassNode api = iris(classes, "api/v0/IrisApi");
            method(api, "getInstance", "()L" + api.name + ";", true);
            method(api, "isShaderPackInUse", "()Z", false);
            method(iris(classes, "gl/blending/DepthColorStorage"), "unlockDepthColor", "()V", true);
            for (String name : new String[]{"uniforms/CapturedRenderingState", "shaderpack/materialmap/WorldRenderingSettings"}) {
                ClassNode state = iris(classes, name);
                field(state, "INSTANCE", "L" + state.name + ";", ACC_PUBLIC | ACC_STATIC, 0);
            }
            ClassNode time = iris(classes, "uniforms/SystemTimeUniforms");
            field(time, "COUNTER", "L" + time.name + "$FrameCounter;", ACC_PUBLIC | ACC_STATIC, 0);
            field(time, "TIMER", "L" + time.name + "$Timer;", ACC_PUBLIC | ACC_STATIC, 0);
            ClassNode lod = iris(classes, "compat/dh/LodRendererEvents");
            field(lod, "atTranslucent", "Z", ACC_STATIC, ACC_FINAL);
            field(lod, "textureWidth", "I", ACC_STATIC, ACC_FINAL);
            field(lod, "textureHeight", "I", ACC_STATIC, ACC_FINAL);
            return true;
        } catch (Exception | LinkageError unsupported) { return false; }
    }

    private static ClassNode iris(DhAbi.Classes classes, String name) throws Exception {
        return classes.read((IRIS + name).replace('/', '.'));
    }

    private static void method(ClassNode type, String name, String desc, boolean isStatic) {
        if (type.methods.stream().noneMatch(m -> m.name.equals(name) && m.desc.equals(desc)
                && (m.access & ACC_PUBLIC) != 0 && ((m.access & ACC_STATIC) != 0) == isStatic))
            throw new IllegalArgumentException(name);
    }

    private static void field(ClassNode type, String name, String desc, int required, int forbidden) {
        if (type.fields.stream().noneMatch(f -> f.name.equals(name) && f.desc.equals(desc)
                && (f.access & required) == required && (f.access & forbidden) == 0))
            throw new IllegalArgumentException(name);
    }
}
