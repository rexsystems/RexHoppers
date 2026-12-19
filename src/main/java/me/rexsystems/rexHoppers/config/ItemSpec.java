package me.rexsystems.rexHoppers.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

/** A menu button from config: material, name, lore. */
public record ItemSpec(String material, String name, List<String> lore, int customModelData) {

    public ItemSpec {
        lore = lore == null ? List.of() : List.copyOf(lore);
    }

    public static ItemSpec read(ConfigurationSection section, String fallbackMaterial) {
        if (section == null) {
            return new ItemSpec(fallbackMaterial, "", List.of(), 0);
        }
        String material = section.getString("material", fallbackMaterial);
        return new ItemSpec(material == null ? fallbackMaterial : material.toUpperCase(Locale.ROOT),
                section.getString("name", ""), section.getStringList("lore"), section.getInt("custom-model-data", 0));
    }
}
