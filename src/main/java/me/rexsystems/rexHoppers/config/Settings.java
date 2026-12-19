package me.rexsystems.rexHoppers.config;

import me.rexsystems.rexHoppers.util.Numbers;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Everything read from config.yml, hoppers.yml and prices.yml. Immutable; a reload makes a new one. */
public final class Settings {

    public final String storageType;
    public final String table;
    public final int autosaveSeconds;
    public final String mysqlHost;
    public final int mysqlPort;
    public final String mysqlDatabase;
    public final String mysqlUser;
    public final String mysqlPassword;
    public final String mysqlParameters;

    public final int engineInterval;
    public final int sweepSeconds;
    public final boolean sweepWithStackers;
    public final int maxKindsPerPush;

    public final boolean ignorePlayerDrops;
    public final boolean ignoreDeathDrops;
    public final boolean ignoreOwnedItems;

    public final int limitDefault;
    public final Map<String, Integer> limitPerType;

    public final boolean ownerOnlyBreak;
    public final boolean requireEmptyToBreak;
    public final boolean explosionProof;

    public final boolean sellingEnabled;
    public final int sellIntervalSeconds;
    public final List<String> priceSources;
    public final int priceCacheSeconds;
    public final boolean summaryEnabled;
    public final int summaryIntervalSeconds;
    public final String summaryDisplay;

    public final Set<String> neverSmelt;
    public final long xpMax;

    public final int linkTimeoutSeconds;
    public final boolean allowHopperLinks;
    public final boolean linkParticles;

    public final String moneyFormat;
    public final boolean compact;

    private final ConfigurationSection menus;
    private final Map<String, String> messages;
    public final List<String> help;
    public final List<String> adminHelp;

    public final Map<String, HopperType> types;
    public final Map<String, BigDecimal> prices;
    public final List<String> warnings;

    public Settings(FileConfiguration config, YamlConfiguration hoppers, YamlConfiguration priceFile) {
        List<String> problems = new ArrayList<>();
        storageType = config.getString("storage.type", "sqlite").trim().toLowerCase(Locale.ROOT);
        table = config.getString("storage.table", "rexhoppers_hoppers");
        autosaveSeconds = Math.max(5, config.getInt("storage.autosave-seconds", 30));
        mysqlHost = config.getString("storage.mysql.host", "localhost");
        mysqlPort = config.getInt("storage.mysql.port", 3306);
        mysqlDatabase = config.getString("storage.mysql.database", "minecraft");
        mysqlUser = config.getString("storage.mysql.username", "root");
        mysqlPassword = config.getString("storage.mysql.password", "");
        mysqlParameters = config.getString("storage.mysql.parameters", "");

        engineInterval = Math.max(1, Math.min(20, config.getInt("engine.interval", 2)));
        sweepSeconds = Math.max(0, config.getInt("engine.sweep-seconds", 5));
        sweepWithStackers = config.getBoolean("engine.sweep-with-stackers", false);
        maxKindsPerPush = Math.max(1, config.getInt("engine.max-kinds-per-push", 8));

        ignorePlayerDrops = config.getBoolean("collection.ignore-player-drops", true);
        ignoreDeathDrops = config.getBoolean("collection.ignore-player-death-drops", true);
        ignoreOwnedItems = config.getBoolean("collection.ignore-owned-items", true);

        limitDefault = config.getInt("limits.default", 50);
        Map<String, Integer> perType = new HashMap<>();
        ConfigurationSection perTypeSection = config.getConfigurationSection("limits.per-type");
        if (perTypeSection != null) {
            for (String key : perTypeSection.getKeys(false)) {
                perType.put(key.toLowerCase(Locale.ROOT), perTypeSection.getInt(key));
            }
        }
        limitPerType = Map.copyOf(perType);

        ownerOnlyBreak = config.getBoolean("protection.owner-only-break", true);
        requireEmptyToBreak = config.getBoolean("protection.require-empty-to-break", true);
        explosionProof = config.getBoolean("protection.explosion-proof", true);

        sellingEnabled = config.getBoolean("selling.enabled", true);
        sellIntervalSeconds = Math.max(5, config.getInt("selling.interval-seconds", 60));
        List<String> sources = new ArrayList<>();
        for (String source : config.getStringList("selling.price-sources")) {
            sources.add(source.trim().toUpperCase(Locale.ROOT));
        }
        if (sources.isEmpty()) {
            sources.add("CONFIG");
        }
        priceSources = List.copyOf(sources);
        priceCacheSeconds = Math.max(0, config.getInt("selling.price-cache-seconds", 60));
        summaryEnabled = config.getBoolean("selling.summary.enabled", true);
        summaryIntervalSeconds = Math.max(10, config.getInt("selling.summary.interval-seconds", 300));
        summaryDisplay = config.getString("selling.summary.display", "chat").toLowerCase(Locale.ROOT);

        Set<String> smelt = new LinkedHashSet<>();
        for (String value : config.getStringList("smelting.never-smelt")) {
            smelt.add(value.trim().toUpperCase(Locale.ROOT));
        }
        neverSmelt = Collections.unmodifiableSet(smelt);
        xpMax = Math.max(0L, config.getLong("xp.max-stored", 5_000_000L));

        linkTimeoutSeconds = Math.max(5, config.getInt("linking.timeout-seconds", 30));
        allowHopperLinks = config.getBoolean("linking.allow-hopper-links", true);
        linkParticles = config.getBoolean("linking.particles", true);

        moneyFormat = config.getString("format.money", "$%amount%");
        compact = config.getBoolean("format.compact", true);

        ConfigurationSection menuSection = config.getConfigurationSection("menus");
        menus = menuSection == null ? new YamlConfiguration() : menuSection;

        Map<String, String> texts = new HashMap<>();
        ConfigurationSection messageSection = config.getConfigurationSection("messages");
        if (messageSection != null) {
            for (String key : messageSection.getKeys(false)) {
                if (messageSection.isString(key)) {
                    texts.put(key, messageSection.getString(key, ""));
                }
            }
        }
        texts.putIfAbsent("prefix", "<dark_gray>[<gold>RexHoppers<dark_gray>] <gray>");
        messages = Map.copyOf(texts);
        help = List.copyOf(config.getStringList("messages.help"));
        adminHelp = List.copyOf(config.getStringList("messages.admin-help"));

        types = Collections.unmodifiableMap(readTypes(hoppers, problems));
        prices = Collections.unmodifiableMap(readPrices(priceFile));
        warnings = List.copyOf(problems);
    }

    static Map<String, HopperType> readTypes(YamlConfiguration file, List<String> problems) {
        Map<String, HopperType> result = new LinkedHashMap<>();
        ConfigurationSection types = file == null ? null : file.getConfigurationSection("types");
        if (types == null) {
            problems.add("hoppers.yml has no 'types' section.");
            return result;
        }
        for (String rawId : types.getKeys(false)) {
            String id = rawId.toLowerCase(Locale.ROOT);
            if (!id.matches("[a-z0-9_-]+")) {
                problems.add("Hopper type '" + rawId + "' skipped: use letters, digits, _ and - only.");
                continue;
            }
            ConfigurationSection section = types.getConfigurationSection(rawId);
            if (section == null) {
                continue;
            }
            ConfigurationSection levelsSection = section.getConfigurationSection("levels");
            if (levelsSection == null || levelsSection.getKeys(false).isEmpty()) {
                problems.add("Hopper type '" + id + "' skipped: it has no levels.");
                continue;
            }
            java.util.TreeMap<Integer, ConfigurationSection> ordered = new java.util.TreeMap<>();
            for (String key : levelsSection.getKeys(false)) {
                Integer number = Numbers.parseInt(key);
                if (number == null || number < 1) {
                    problems.add("Hopper type '" + id + "': level '" + key + "' is not a number from 1 up.");
                    continue;
                }
                ordered.put(number, levelsSection.getConfigurationSection(key));
            }
            java.util.TreeMap<Integer, LevelSpec> levels = new java.util.TreeMap<>();
            LevelSpec below = null;
            for (Map.Entry<Integer, ConfigurationSection> entry : ordered.entrySet()) {
                LevelSpec spec = LevelSpec.read(entry.getKey(), entry.getValue(), below);
                levels.put(entry.getKey(), spec);
                below = spec;
            }
            if (levels.isEmpty()) {
                problems.add("Hopper type '" + id + "' skipped: no valid levels.");
                continue;
            }
            CollectMode collect = CollectMode.parse(section.getString("collect"), CollectMode.NONE);
            List<String> captureNames = section.getStringList("capture");
            java.util.Set<CaptureSource> capture = CaptureSource.parse(captureNames);
            if (collect != CollectMode.NONE && capture.isEmpty() && !captureNames.isEmpty()) {
                problems.add("Hopper type '" + id + "': no known capture source in " + captureNames + ".");
            }
            List<String> defaultFilter = new ArrayList<>();
            for (String value : section.getStringList("default-filter.items")) {
                defaultFilter.add(value.trim().toUpperCase(Locale.ROOT));
            }
            result.put(id, new HopperType(
                    id,
                    section.getString("display", id),
                    section.getStringList("lore"),
                    section.getString("material", "HOPPER").toUpperCase(Locale.ROOT),
                    section.getBoolean("glow", true),
                    collect,
                    capture,
                    Math.max(0, section.getInt("per-chunk-limit", 0)),
                    FilterMode.parse(section.getString("default-filter.mode"), FilterMode.OFF),
                    defaultFilter,
                    levels));
        }
        return result;
    }

    static Map<String, BigDecimal> readPrices(YamlConfiguration file) {
        Map<String, BigDecimal> result = new HashMap<>();
        ConfigurationSection section = file == null ? null : file.getConfigurationSection("prices");
        if (section == null) {
            return result;
        }
        for (String key : section.getKeys(false)) {
            BigDecimal price = Cost.decimal(section.get(key));
            if (price.signum() > 0) {
                result.put(key.toUpperCase(Locale.ROOT), price);
            }
        }
        return result;
    }

    public String message(String key) {
        String value = messages.get(key);
        if (value == null) {
            return "";
        }
        return value.replace("{prefix}", messages.getOrDefault("prefix", ""));
    }

    public String text(String key, String fallback) {
        String value = messages.get(key);
        return value == null ? fallback : value;
    }

    public ItemSpec item(String path, String fallbackMaterial) {
        return ItemSpec.read(menus.getConfigurationSection(path), fallbackMaterial);
    }

    public String menuString(String path, String fallback) {
        return menus.getString(path, fallback);
    }

    public HopperType type(String id) {
        return id == null ? null : types.get(id.toLowerCase(Locale.ROOT));
    }

    public String money(double amount) {
        return moneyFormat.replace("%amount%", Numbers.format(amount, compact)).replace("{amount}", Numbers.format(amount, compact));
    }

    public String number(long amount) {
        return Numbers.format(amount, compact);
    }

    /** Default limit for a type, or -2 when the type has no own limit. */
    public int typeLimit(String type) {
        Integer value = limitPerType.get(type);
        return value == null ? -2 : value;
    }
}
