package me.rexsystems.rexHoppers.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsTest {

    static YamlConfiguration resource(String name) {
        InputStream stream = SettingsTest.class.getClassLoader().getResourceAsStream(name);
        assertNotNull(stream, name + " missing");
        return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    static Settings defaults() {
        return new Settings(resource("config.yml"), resource("hoppers.yml"), resource("prices.yml"));
    }

    @Test
    void defaultFilesLoadWithoutWarnings() {
        Settings settings = defaults();
        assertTrue(settings.warnings.isEmpty(), settings.warnings.toString());
        assertEquals(Set.of("upgraded", "chunk", "mob", "farm"), settings.types.keySet());
    }

    @Test
    void chunkHopperCollectsEverything() {
        HopperType chunk = defaults().type("chunk");
        assertEquals(CollectMode.CHUNK, chunk.collect());
        assertTrue(chunk.captures(CaptureSource.ITEM_SPAWN));
        assertTrue(chunk.captures(CaptureSource.MOB_DEATH));
        assertEquals(1, chunk.perChunkLimit());
        assertEquals(5, chunk.maxLevel());
    }

    @Test
    void levelsInheritFromBelow() {
        HopperType chunk = defaults().type("chunk");
        LevelSpec two = chunk.level(2);
        assertEquals(9, two.filterSlots(), "filter-slots comes from level 1");
        assertFalse(two.autoSell());
        assertTrue(chunk.level(3).autoSell());
        assertTrue(chunk.level(5).autoSell(), "auto-sell stays unlocked once unlocked");
        assertEquals(0, new BigDecimal("25000").compareTo(two.cost().money()));
        assertTrue(chunk.level(1).cost().isFree());
    }

    @Test
    void levelsClampOutOfRange() {
        HopperType chunk = defaults().type("chunk");
        assertEquals(1, chunk.level(0).level());
        assertEquals(5, chunk.level(99).level());
        assertEquals(null, chunk.next(5));
    }

    @Test
    void mobHopperKeepsXp() {
        HopperType mob = defaults().type("mob");
        assertTrue(mob.level(1).xp());
        assertFalse(mob.captures(CaptureSource.ITEM_SPAWN));
    }

    @Test
    void farmHopperStartsWithCropWhitelist() {
        HopperType farm = defaults().type("farm");
        assertEquals(FilterMode.WHITELIST, farm.defaultFilterMode());
        assertTrue(farm.defaultFilter().contains("WHEAT"));
        assertTrue(farm.defaultFilter().contains("SUGAR_CANE"));
    }

    @Test
    void costCanMixParts() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("a:\n  cost: { money: 10, xp-levels: 5, item: diamond_block, item-amount: 3 }\nb:\n  cost: 250\n");
        Cost mixed = Cost.read(yaml.getConfigurationSection("a"), "cost");
        assertEquals(0, BigDecimal.TEN.compareTo(mixed.money()));
        assertEquals(5, mixed.xpLevels());
        assertEquals("DIAMOND_BLOCK", mixed.itemMaterial());
        assertEquals(3, mixed.itemAmount());
        Cost plain = Cost.read(yaml.getConfigurationSection("b"), "cost");
        assertEquals(0, new BigDecimal("250").compareTo(plain.money()));
        assertFalse(plain.hasItems());
    }

    @Test
    void pricesAreRead() {
        Settings settings = defaults();
        assertEquals(0, new BigDecimal("2").compareTo(settings.prices.get("WHEAT")));
    }

    @Test
    void moneyFormat() {
        Settings settings = defaults();
        assertEquals("$1,500", settings.money(1500));
        assertEquals("$25K", settings.money(25_000));
    }

    @Test
    void captureSourcesParse() {
        assertEquals(Set.of(CaptureSource.values()), CaptureSource.parse(java.util.List.of("all")));
        assertEquals(Set.of(CaptureSource.MOB_DEATH), CaptureSource.parse(java.util.List.of("mob-death", "nonsense")));
    }

    /** Every message key the code sends must exist in config.yml, or players would see nothing. */
    @Test
    void everyMessageKeyUsedInCodeExists() throws IOException {
        YamlConfiguration config = resource("config.yml");
        Pattern send = Pattern.compile("Messages\\.send\\([^;]*?,\\s*\"([a-z0-9-]+)\"");
        Pattern message = Pattern.compile("\\.message\\(\"([a-z0-9-]+)\"\\)");
        Pattern text = Pattern.compile("\\.text\\(\"([a-z0-9-]+)\"");
        Set<String> used = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                String source = Files.readString(file);
                for (Pattern pattern : new Pattern[]{send, message, text}) {
                    Matcher matcher = pattern.matcher(source);
                    while (matcher.find()) {
                        used.add(matcher.group(1));
                    }
                }
            }
        }
        assertFalse(used.isEmpty());
        Set<String> missing = new LinkedHashSet<>();
        for (String key : used) {
            if (!config.isSet("messages." + key)) {
                missing.add(key);
            }
        }
        assertTrue(missing.isEmpty(), "Missing message keys: " + missing);
    }
}
