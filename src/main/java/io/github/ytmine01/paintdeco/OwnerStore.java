package io.github.ytmine01.paintdeco;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class OwnerStore {
    record RemovedOwners(List<String> names) {}
    private final PaintDecoPlugin plugin;
    private final File file;
    private final Map<String, Map<UUID, String>> owners = new LinkedHashMap<>();
    private YamlConfiguration yaml;

    OwnerStore(PaintDecoPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "users.yml");
    }

    synchronized void load() throws IOException {
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        Map<String, Map<UUID, String>> parsed = new LinkedHashMap<>();
        ConfigurationSection root = loaded.getConfigurationSection("images");
        if (root != null) for (String image : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(image);
            if (section == null) continue;
            Map<UUID, String> entries = new LinkedHashMap<>();
            for (String key : section.getKeys(false)) {
                try { entries.put(UUID.fromString(key), section.getString(key, key)); }
                catch (IllegalArgumentException ignored) { plugin.getLogger().warning("Invalid UUID in users.yml: " + key); }
            }
            parsed.put(image, entries);
        }
        this.yaml = loaded;
        owners.clear();
        owners.putAll(parsed);
    }

    synchronized Set<UUID> ownersOf(String image) { return Set.copyOf(owners.getOrDefault(image, Map.of()).keySet()); }

    synchronized RemovedOwners removeImage(String image) throws IOException {
        Map<UUID, String> removed = owners.remove(image);
        if (removed == null || removed.isEmpty()) return new RemovedOwners(List.of());
        yaml.set("images." + image, null);
        yaml.save(file);
        return new RemovedOwners(new ArrayList<>(removed.values()));
    }
}
