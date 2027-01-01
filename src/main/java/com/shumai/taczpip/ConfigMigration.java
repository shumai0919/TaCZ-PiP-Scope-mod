package com.shumai.taczpip;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Move old keys before Forge corrects unknown settings back to defaults. */
final class ConfigMigration {
    static void upgrade(Path path, UnmodifiableConfig layout) {
        if (!Files.isRegularFile(path)) return;
        try {
            String original = Files.readString(path);
            CommentedConfig config = new TomlParser().parse(original);
            boolean changed = move(config, "performance.lensQuality", "lensQuality");
            changed |= config.remove("lockOpticalModelView") != null;
            changed |= move(config, "zoomTransitionSeconds", "ads.zoomTransitionSeconds");
            changed |= move(config, "debug.fitSmallScopes", "ads.fitSmallScopes");
            changed |= move(config, "debug.minLensHeight", "ads.minLensHeight");
            if (config.get("debug") instanceof UnmodifiableConfig debug && debug.valueMap().isEmpty()) {
                config.remove("debug");
                changed = true;
            }
            for (String group : new String[]{"optics", "light", "surface", "weaponView"}) {
                UnmodifiableConfig section = layout.get(group);
                for (String key : section.valueMap().keySet()) {
                    changed |= move(config, key, group + "." + key);
                }
            }
            if (!changed) return;
            String updated = new TomlWriter().writeToString(config);
            new TomlParser().parse(updated);
            Path tmp = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
            try {
                Files.writeString(tmp, updated);
                Path backup = path.resolveSibling(path.getFileName() + ".before-groups.bak");
                if (!Files.exists(backup)) Files.copy(path, backup);
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not migrate " + path, e);
        }
    }

    private static boolean move(CommentedConfig config, String oldKey, String newKey) {
        if (!config.contains(oldKey)) return false;
        Object value = config.remove(oldKey);
        if (!config.contains(newKey)) config.set(newKey, value);
        return true;
    }
}
