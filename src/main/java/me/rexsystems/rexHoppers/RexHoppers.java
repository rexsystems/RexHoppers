package me.rexsystems.rexHoppers;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import me.rexsystems.rexHoppers.command.HoppersCommand;
import me.rexsystems.rexHoppers.config.ConfigManager;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hook.HopperExpansion;
import me.rexsystems.rexHoppers.hook.VaultHook;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.ChunkKeys;
import me.rexsystems.rexHoppers.hopper.HopperEngine;
import me.rexsystems.rexHoppers.hopper.HopperItems;
import me.rexsystems.rexHoppers.hopper.HopperManager;
import me.rexsystems.rexHoppers.hopper.HopperService;
import me.rexsystems.rexHoppers.hopper.Limits;
import me.rexsystems.rexHoppers.hopper.LinkSessions;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.listener.BlockListener;
import me.rexsystems.rexHoppers.listener.ChunkListener;
import me.rexsystems.rexHoppers.listener.CollectListener;
import me.rexsystems.rexHoppers.listener.InteractListener;
import me.rexsystems.rexHoppers.menu.MenuListener;
import me.rexsystems.rexHoppers.menu.Menus;
import me.rexsystems.rexHoppers.sell.SellService;
import me.rexsystems.rexHoppers.storage.HopperCodec;
import me.rexsystems.rexHoppers.storage.HopperRow;
import me.rexsystems.rexHoppers.storage.HopperStore;
import me.rexsystems.rexHoppers.util.SchedulerUtils;
import org.bstats.bukkit.Metrics;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class RexHoppers extends JavaPlugin {

    /** bStats plugin id. 0 keeps metrics off until an id is registered on bstats.org. */
    private static final int BSTATS_PLUGIN_ID = 36154;

    private static volatile RexHoppers instance;

    private ConfigManager configManager;
    private HopperManager hoppers;
    private HopperItems items;
    private HopperService service;
    private HopperEngine engine;
    private SellService sell;
    private Limits limits;
    private final LinkSessions links = new LinkSessions();
    private Menus menus;
    private HopperStore store;
    private HopperExpansion expansion;

    private ScheduledTask autosaveTask;
    private ScheduledTask summaryTask;
    private ScheduledTask menuTask;

    public static RexHoppers instance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        configManager = new ConfigManager(this);
        Settings settings = configManager.load();
        hoppers = new HopperManager(this::settings);
        items = new HopperItems(this);
        service = new HopperService(this);
        engine = new HopperEngine(this);
        sell = new SellService(this);
        limits = new Limits(this);
        menus = new Menus(this);

        store = new HopperStore(new HopperStore.Options(settings.storageType, new File(getDataFolder(), "hoppers.db"),
                settings.mysqlHost, settings.mysqlPort, settings.mysqlDatabase, settings.mysqlUser,
                settings.mysqlPassword, settings.mysqlParameters, settings.table), getLogger());
        try {
            store.open();
            List<HopperRow> rows = store.loadAll().get(60, TimeUnit.SECONDS);
            int broken = 0;
            for (HopperRow row : rows) {
                RexHopper hopper = HopperCodec.fromRow(row);
                if (hopper == null) {
                    broken++;
                    continue;
                }
                hoppers.register(hopper);
                if (settings.type(hopper.type()) == null) {
                    getLogger().warning("Hopper at " + hopper.pos().pretty() + " has type '" + hopper.type()
                            + "', which is not in hoppers.yml. It stays paused until the type is back.");
                }
            }
            getLogger().info("Loaded " + hoppers.size() + " hoppers from " + settings.storageType + "."
                    + (broken > 0 ? " Skipped " + broken + " broken rows." : ""));
        } catch (Exception failure) {
            getLogger().severe("Could not open hopper storage: " + failure.getMessage());
            getLogger().severe("RexHoppers is disabled so no hopper data is lost. Fix the storage settings and restart.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        service.smelter().build(settings.neverSmelt);

        getServer().getPluginManager().registerEvents(new BlockListener(this), this);
        getServer().getPluginManager().registerEvents(new CollectListener(this), this);
        getServer().getPluginManager().registerEvents(new InteractListener(this), this);
        getServer().getPluginManager().registerEvents(new ChunkListener(this), this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);

        HoppersCommand command = new HoppersCommand(this);
        PluginCommand pluginCommand = getCommand("rexhoppers");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            expansion = new HopperExpansion(this);
            expansion.register();
        }
        if (BSTATS_PLUGIN_ID > 0) {
            new Metrics(this, BSTATS_PLUGIN_ID);
        }
        if (!VaultHook.available()) {
            getLogger().info("No Vault economy found. Hoppers work, but selling and money upgrades are off.");
        }

        activateLoadedChunks();
        engine.start();
        startTimers();
        getLogger().info("RexHoppers enabled with " + settings.types.size() + " hopper types.");
    }

    @Override
    public void onDisable() {
        if (engine != null) {
            engine.stop();
        }
        SchedulerUtils.cancel(autosaveTask);
        SchedulerUtils.cancel(summaryTask);
        SchedulerUtils.cancel(menuTask);
        if (expansion != null) {
            expansion.unregister();
            expansion = null;
        }
        if (store != null && hoppers != null) {
            List<HopperRow> rows = new ArrayList<>();
            for (RexHopper hopper : hoppers.all()) {
                if (hopper.dirty() && !hopper.removed()) {
                    hopper.clean();
                    rows.add(HopperCodec.toRow(hopper));
                }
            }
            store.save(rows);
            store.close();
            getLogger().info("Saved " + rows.size() + " changed hoppers.");
        }
        links.clear();
        instance = null;
    }

    private void startTimers() {
        Settings settings = settings();
        SchedulerUtils.cancel(autosaveTask);
        SchedulerUtils.cancel(summaryTask);
        SchedulerUtils.cancel(menuTask);
        long autosave = settings.autosaveSeconds * 20L;
        autosaveTask = SchedulerUtils.runAsyncTimer(this, this::autosave, autosave, autosave);
        long summary = settings.summaryIntervalSeconds * 20L;
        summaryTask = SchedulerUtils.runAsyncTimer(this, () -> sell.flushSummaries(), summary, summary);
        menuTask = SchedulerUtils.runSyncTimer(this, () -> menus.refreshOpen(), 20L, 20L);
    }

    public void reload() {
        Settings settings = configManager.load();
        for (RexHopper hopper : hoppers.all()) {
            hoppers.refresh(hopper);
        }
        sell.prices().clear();
        SchedulerUtils.runSync(this, () -> service.smelter().build(settings.neverSmelt));
        engine.start();
        startTimers();
    }

    private void autosave() {
        List<RexHopper> dirty = new ArrayList<>();
        for (RexHopper hopper : hoppers.all()) {
            if (hopper.dirty()) {
                dirty.add(hopper);
            }
        }
        save(dirty);
    }

    /** Queues these hoppers for a background write. */
    public void save(Collection<RexHopper> list) {
        if (list.isEmpty() || store == null) {
            return;
        }
        List<HopperRow> rows = new ArrayList<>(list.size());
        for (RexHopper hopper : list) {
            if (hopper.removed()) {
                continue;
            }
            hopper.clean();
            rows.add(HopperCodec.toRow(hopper));
        }
        store.save(rows);
    }

    /** Writes one hopper right away (still off the main thread). Used after selling and taking items out. */
    public void saveNow(RexHopper hopper) {
        save(List.of(hopper));
    }

    private void activateLoadedChunks() {
        for (Map.Entry<String, Set<Long>> entry : hoppers.chunksWithHoppers().entrySet()) {
            World world = getServer().getWorld(entry.getKey());
            if (world == null) {
                continue;
            }
            for (long chunk : entry.getValue()) {
                int cx = ChunkKeys.x(chunk);
                int cz = ChunkKeys.z(chunk);
                SchedulerUtils.runAtChunk(this, world, cx, cz, () -> {
                    if (world.isChunkLoaded(cx, cz)) {
                        activateChunk(world, chunk);
                    }
                });
            }
        }
    }

    /** Called on the chunk's own region when it loads: drops hoppers whose block is gone and wakes the rest. */
    public void activateChunk(World world, long chunk) {
        List<RexHopper> list = hoppers.inChunk(world.getName(), chunk);
        if (list.isEmpty()) {
            return;
        }
        for (RexHopper hopper : list) {
            BlockPos pos = hopper.pos();
            if (world.getBlockAt(pos.x(), pos.y(), pos.z()).getType() != Material.HOPPER) {
                removeOrphan(hopper);
            }
        }
        hoppers.chunkActive(world.getName(), chunk, true);
    }

    public RexHopper createHopper(BlockPos pos, HopperType type, int level, Player owner) {
        RexHopper hopper = new RexHopper(UUID.randomUUID(), pos, type.id(), level, owner.getUniqueId(),
                owner.getName(), System.currentTimeMillis());
        hopper.loadFilter(type.defaultFilterMode(), type.defaultFilter(), List.of());
        hoppers.register(hopper);
        hoppers.chunkActive(pos.world(), pos.chunkKey(), true);
        saveNow(hopper);
        return hopper;
    }

    /** Unregisters a hopper and deletes its row. The block itself is left alone. */
    public void removeHopper(RexHopper hopper) {
        hoppers.unregister(hopper);
        store.delete(hopper.id().toString());
    }

    /** A hopper whose block is gone (WorldEdit, another plugin, a world reset). */
    public void removeOrphan(RexHopper hopper) {
        if (hopper.removed()) {
            return;
        }
        long stored;
        synchronized (hopper.lock()) {
            stored = hopper.storage().total();
        }
        getLogger().info("Removed the hopper at " + hopper.pos().pretty() + " owned by " + hopper.ownerName()
                + ": its block is no longer a hopper" + (stored > 0 ? " (" + stored + " stored items lost)." : "."));
        removeHopper(hopper);
    }

    public Settings settings() {
        return configManager.settings();
    }

    public HopperManager hoppers() {
        return hoppers;
    }

    public HopperItems items() {
        return items;
    }

    public HopperService service() {
        return service;
    }

    public HopperEngine engine() {
        return engine;
    }

    public SellService sell() {
        return sell;
    }

    public Limits limits() {
        return limits;
    }

    public LinkSessions links() {
        return links;
    }

    public Menus menus() {
        return menus;
    }
}
