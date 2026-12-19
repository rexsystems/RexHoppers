package me.rexsystems.rexHoppers.config;

import me.rexsystems.rexHoppers.RexHoppers;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public final class ConfigManager {

    private final RexHoppers plugin;
    private volatile Settings settings;

    public ConfigManager(RexHoppers plugin) {
        this.plugin = plugin;
    }

    public Settings load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        new ConfigAutoUpdater(plugin).update();
        plugin.reloadConfig();
        YamlConfiguration hoppers = loadFile("hoppers.yml");
        YamlConfiguration prices = loadFile("prices.yml");
        Settings loaded = new Settings(plugin.getConfig(), hoppers, prices);
        for (String warning : loaded.warnings) {
            plugin.getLogger().warning(warning);
        }
        if (loaded.types.isEmpty()) {
            plugin.getLogger().severe("No hopper types loaded. Check hoppers.yml.");
        }
        this.settings = loaded;
        return loaded;
    }

    private YamlConfiguration loadFile(String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.exists()) {
            plugin.saveResource(name, false);
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    public Settings settings() {
        return settings;
    }
}
