package com.shumai.taczpip;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

public class ConfigMigrationTest {
    public static void main(String[] args) throws Exception {
        var layout = CommentedConfig.inMemory();
        var paths = new LinkedHashMap<String, String>();
        String prefix = "";
        var token = Pattern.compile("\\.(push|pop|define\\w*)\\(\"?([\\w]*)");
        for (String line : Files.readAllLines(Path.of("src/main/java/com/shumai/taczpip/PrototypeConfig.java"))) {
            var match = token.matcher(line);
            if (!match.find()) continue;
            String key = match.group(2);
            switch (match.group(1)) {
                case "push" -> prefix = key + ".";
                case "pop" -> prefix = "";
                default -> {
                    layout.set(prefix + key, true);
                    String old = key.equals("lensQuality") || prefix.equals("performance.") ? "performance." + key : key;
                    if (!key.equals("fitSmallScopes") && !key.equals("minLensHeight")) paths.put(old, prefix + key);
                }
            }
        }
        if (paths.size() != 48 || !"lensQuality".equals(paths.get("performance.lensQuality"))) throw new AssertionError(paths);
        Path file = Files.createTempDirectory(Path.of("work"), "config-test").resolve("client.toml");
        Files.copy(Path.of(args[0]), file);
        String original = Files.readString(file);
        var before = new TomlParser().parse(original);
        ConfigMigration.upgrade(file, layout);
        String migrated = Files.readString(file);
        var after = new TomlParser().parse(migrated);
        if (after.contains("lockOpticalModelView")) throw new AssertionError("Obsolete lock setting");
        for (var entry : paths.entrySet()) {
            String old = entry.getKey(), dest = entry.getValue();
            if (!before.contains(old) || !Objects.equals(before.get(old), after.get(dest))
                    || (!old.equals(dest) && after.contains(old))) throw new AssertionError(old);
        }
        ConfigMigration.upgrade(file, layout);
        if (!Files.readString(file).equals(migrated) || !Files.readString(Path.of(file + ".before-groups.bak")).equals(original))
            throw new AssertionError("Repeat migration or backup mismatch");
        Files.writeString(file, "lensQuality = 'HIGH'\n[performance]\nlensQuality = 'LOW'\n");
        ConfigMigration.upgrade(file, layout);
        if (!"HIGH".equals(new TomlParser().parse(Files.readString(file)).get("lensQuality"))) throw new AssertionError();
        Files.writeString(file, "lockOpticalModelView=false\nzoomTransitionSeconds=0.31\n[debug]\nfitSmallScopes=false\nminLensHeight=24\n");
        ConfigMigration.upgrade(file, layout);
        var preview = new TomlParser().parse(Files.readString(file));
        if (preview.contains("debug") || preview.contains("lockOpticalModelView")
                || !Boolean.FALSE.equals(preview.get("ads.fitSmallScopes"))
                || !Integer.valueOf(24).equals(preview.get("ads.minLensHeight"))
                || !Double.valueOf(.31).equals(preview.get("ads.zoomTransitionSeconds"))) throw new AssertionError(preview);
        Files.writeString(file, "[debug]\nfitSmallScopes=false\nminLensHeight=24\n[ads]\nfitSmallScopes=true\nminLensHeight=19\n");
        ConfigMigration.upgrade(file, layout);
        var mixed = new TomlParser().parse(Files.readString(file));
        if (mixed.contains("debug") || !Boolean.TRUE.equals(mixed.get("ads.fitSmallScopes"))
                || !Integer.valueOf(19).equals(mixed.get("ads.minLensHeight"))) throw new AssertionError(mixed);
        System.out.println("PASS: " + paths.size() + " settings, backup, repeat startup, new key precedence");
    }
}
