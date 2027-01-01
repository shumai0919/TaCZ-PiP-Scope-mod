import java.util.*;
import java.util.jar.JarFile;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Check the actual reobfuscated PiP artifact against a TaCZ JAR without loading Minecraft. */
public class TaczCompatibilityTest {
    static final String ROOT = "com/tacz/guns/";
    static final String MIX = "com/shumai/taczpip/mixin/";
    static final String BUFFER = "Lnet/minecraft/client/renderer/MultiBufferSource;";
    static final Map<String,ClassNode> classes = new HashMap<>();
    static final Set<String> errors = new TreeSet<>();
    static ClassNode read(JarFile jar, String name) throws Exception {
        try (var in = jar.getInputStream(jar.getJarEntry(name + ".class"))) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
            return node;
        }
    }
    static boolean has(String owner, String name, String desc) {
        ClassNode c = classes.get(owner);
        if (c == null) return false;
        if (c.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals(desc))
                || c.fields.stream().anyMatch(f -> f.name.equals(name) && f.desc.equals(desc))) return true;
        return has(c.superName,name,desc) || c.interfaces.stream().anyMatch(i -> has(i,name,desc));
    }
    static void check(String owner, String name, String desc) {
        if (owner.startsWith(ROOT) && !has(owner,name,desc)) errors.add(owner+"."+name+desc);
    }
    static void checkHandle(Handle h) { check(h.getOwner(),h.getName(),h.getDesc()); }
    static Object value(AnnotationNode a, String key) {
        if (a.values != null) for (int i=0;i<a.values.size();i+=2)
            if (a.values.get(i).equals(key)) return a.values.get(i+1);
        return null;
    }
    static void hooks(JarFile pip, String mixin, String target, boolean buffered) throws Exception {
        ClassNode c = classes.get(ROOT+"client/model/"+target);
        ClassNode mix = read(pip,MIX+mixin);
        int checked = 0;
        for (var m:mix.methods) {
            if (m.visibleAnnotations == null) continue;
            for (var a:m.visibleAnnotations) {
                if (a.desc.endsWith("/Invoker;")) {
                    check(c.name,(String)value(a,"value"),m.desc);
                    checked++;
                }
                if (a.desc.endsWith("/ModifyVariable;") && mixin.equals("ScopeTextBufferMixin")) {
                    var selector = ((List<?>)value(a,"method")).get(0);
                    var targetMethod = c.methods.stream().filter(t -> (t.name+t.desc).equals(selector)).findFirst().orElseThrow();
                    if (!m.desc.equals("("+BUFFER+")"+BUFFER) ||
                            ((targetMethod.access ^ m.access) & Opcodes.ACC_STATIC) != 0)
                        errors.add("Text buffer handler signature");
                    checked++;
                    continue;
                }
                if (!a.desc.endsWith("/Inject;") || m.desc.contains(BUFFER)!=buffered) continue;
                var selector = ((List<?>)value(a,"method")).get(0);
                var at = (AnnotationNode)((List<?>)value(a,"at")).get(0);
                var call = value(at,"target");
                var method=c.methods.stream().filter(t->(t.name+t.desc).equals(selector)).findFirst().orElseThrow();
                checked++;
                String callback = method.desc.replace(")V","Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V");
                if (!callback.equals(m.desc)) errors.add(m.name+" callback");
                if (call!=null) {
                    int count=0;
                    for (var i:method.instructions) if (i instanceof MethodInsnNode n
                            && call.equals("L"+n.owner+";"+n.name+n.desc)) count++;
                    if(count!=1) errors.add(m.name+" matched "+count);
                }
            }
        }
        if (checked != (mixin.equals("BedrockGunModelMixin") || mixin.endsWith("ModelVertexReuseMixin") ? 2 : 1))
            errors.add("Unexpected number of hooks in "+mixin+": "+checked);
    }
    public static void main(String[] args) throws Exception {
        if(args.length<2) throw new IllegalArgumentException("PiP.jar TaCZ.jar ...");
        try(var pip=new JarFile(args[0])) {
            for(int k=1;k<args.length;k++) try(var tacz=new JarFile(args[k])) {
                classes.clear();
                errors.clear();
                for(var e:tacz.stream().filter(e->e.getName().startsWith(ROOT)&&e.getName().endsWith(".class")).toList()) {
                    var name=e.getName().replace(".class","");
                    classes.put(name,read(tacz,name));
                }
                for(var e:pip.stream().filter(e->e.getName().endsWith(".class")).toList()) {
                    var c=read(pip,e.getName().replace(".class",""));
                    for(var m:c.methods) for(var i:m.instructions) {
                        if(i instanceof MethodInsnNode n) check(n.owner,n.name,n.desc);
                        if(i instanceof FieldInsnNode f) check(f.owner,f.name,f.desc);
                        if(i instanceof InvokeDynamicInsnNode d)
                            for(var arg:d.bsmArgs) if(arg instanceof Handle h) checkHandle(h);
                    }
                }
                boolean buffered=classes.get(ROOT+"client/model/BedrockAttachmentModel").methods.stream()
                        .anyMatch(m->m.name.equals("renderOcularAndDivision")&&m.desc.endsWith(BUFFER+")V"));
                var camera = classes.get(ROOT+"client/event/CameraSetupEvent");
                int interpolations = 0;
                for (var method : camera.methods) {
                    if (!method.name.equals("applyGunModelFovModifying")) continue;
                    for (var i : method.instructions)
                        if (i instanceof MethodInsnNode call && call.owner.equals("net/minecraft/util/Mth")
                                && call.name.equals("m_14179_") && call.desc.equals("(FFF)F")) interpolations++;
                }
                if (interpolations < 1 || interpolations > 2)
                    errors.add("Unexpected ADS model FOV interpolation count: "+interpolations);
                int positions = 0, depthWrites = 0, handProgressCalls = 0;
                for (var method : classes.get(ROOT+"client/event/FirstPersonRenderGunEvent").methods) {
                    if (method.name.equals("applyFirstPersonGunTransform")) {
                        for (var i : method.instructions) if (i instanceof MethodInsnNode call
                                && call.owner.equals(ROOT+"client/event/FirstPersonRenderGunEvent")
                                && call.name.equals("applyGunMovements")
                                && call.desc.equals("(L"+ROOT+"client/model/BedrockGunModel;FF)V")) handProgressCalls++;
                    }
                    if (!method.name.equals("applyFirstPersonPositioningTransform")) continue;
                    for (var i : method.instructions) if (i instanceof MethodInsnNode call) {
                        if (call.owner.equals(ROOT+"util/math/MathUtil") && call.name.equals("applyMatrixLerp")
                                && call.desc.equals("(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;F)V")) positions++;
                        if (call.owner.equals("org/joml/Matrix4f") && call.name.equals("m32")
                                && call.desc.equals("(F)Lorg/joml/Matrix4f;")) {
                            if (positions != 3) errors.add("Unexpected depth curve order");
                            depthWrites++;
                        }
                    }
                }
                if (handProgressCalls != 1) errors.add("Unexpected ADS hand progress hook count");
                if (positions != 5 || depthWrites != (buffered ? 1 : 0)) errors.add("Unexpected ADS positioning layout");
                hooks(pip,"BedrockGunModelMixin","BedrockGunModel",buffered);
                hooks(pip,"BedrockAttachmentModelMixin","BedrockAttachmentModel",buffered);
                hooks(pip,buffered?"BufferedPartInvoker":"LegacyPartInvoker","BedrockAttachmentModel",buffered);
                hooks(pip,buffered?"BufferedModelVertexReuseMixin":"BedrockModelVertexReuseMixin","bedrock/BedrockModel",buffered);
                if(buffered) hooks(pip,"BufferedModelInvoker","bedrock/BedrockModel",true);
                if(buffered) hooks(pip,"ScopeTextBufferMixin","functional/TextShowRender",true);
                if(!errors.isEmpty()) throw new AssertionError(args[k]+": "+errors);
                System.out.println("PASS "+args[k]+" buffered="+buffered);
            }
        }
    }
}
