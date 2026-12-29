import com.shumai.taczpip.compat.DhAbi;
import com.shumai.taczpip.compat.RendererAbi;
import java.io.*;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

public class RendererAbiTest {
    public static void main(String[] args) throws Exception {
        if (args.length == 0) throw new IllegalArgumentException("Pass renderer JARs");
        DhAbi.Classes absent = name -> { throw new ClassNotFoundException(name); };
        if (RendererAbi.oculus(absent) || RendererAbi.embeddium(absent)
                || RendererAbi.embeddiumVersion("0.3.26+mc1.20.1")
                || RendererAbi.embeddiumVersion("0.3.31+mc1.20.4")
                || RendererAbi.oculusVersion("1.8.1")) throw new AssertionError("Unexpected match");
        for (String path : args) try (JarFile jar = new JarFile(path)) {
            DhAbi.Classes classes = name -> {
                var entry = jar.getEntry(name.replace('.', '/') + ".class");
                if (entry == null) throw new ClassNotFoundException(name);
                try (var in = jar.getInputStream(entry)) {
                    var node = new ClassNode();
                    new ClassReader(in).accept(node, ClassReader.SKIP_CODE);
                    return node;
                }
            };
            boolean iris = new File(path).getName().startsWith("oculus-");
            boolean expected = !path.endsWith("1.6.15a.jar");
            String version;
            try (var in = jar.getInputStream(jar.getEntry("META-INF/mods.toml"))) {
                version = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                        .split("version=\"")[1].split("\"")[0];
            }
            boolean matches = iris ? RendererAbi.oculus(classes) : RendererAbi.embeddium(classes);
            boolean allowed = iris ? RendererAbi.oculusVersion(version) : RendererAbi.embeddiumVersion(version);
            if (matches != expected || allowed != expected)
                throw new AssertionError(path + " ABI=" + matches + " version=" + allowed);
            DhAbi.Classes changed = name -> {
                var node = classes.read(name);
                node.methods.removeIf(m -> m.name.equals("scheduleTerrainUpdate") || m.name.equals("getProgramOverride"));
                return node;
            };
            if (iris ? RendererAbi.oculus(changed) : RendererAbi.embeddium(changed))
                throw new AssertionError("Accepted missing method: " + path);
            System.out.println("PASS " + version + " enabled=" + expected);
        }
    }
}
