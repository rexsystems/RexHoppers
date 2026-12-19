package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.config.FilterMode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * One placed hopper. Every field that can change is read and written while holding
 * {@link #lock()}; on Folia different regions can touch the same hopper (a link, a menu).
 * Never hold the locks of two hoppers at the same time.
 */
public final class RexHopper {

    private final Object lock = new Object();

    private final UUID id;
    private final BlockPos pos;
    private String type;
    private int level;
    private UUID owner;
    private String ownerName;

    private final Set<UUID> trusted = new LinkedHashSet<>();
    private final Ledger storage = new Ledger(0L);
    private long xp;

    private FilterMode filterMode = FilterMode.OFF;
    private final Set<String> filter = new LinkedHashSet<>();
    private final Set<String> voidList = new LinkedHashSet<>();

    private final List<BlockPos> links = new ArrayList<>();
    private int linkCursor;

    private boolean collect = true;
    private boolean autoSell = false;
    private boolean autoSmelt = false;
    private boolean pull = true;

    private long collected;
    private long sold;
    private double earned;

    private final long placedAt;

    // Runtime only.
    private volatile boolean dirty;
    private volatile boolean active;
    private volatile boolean removed;
    private long nextTransfer;
    private long nextSweep;
    private long nextSell;

    public RexHopper(UUID id, BlockPos pos, String type, int level, UUID owner, String ownerName, long placedAt) {
        this.id = id;
        this.pos = pos;
        this.type = type;
        this.level = Math.max(1, level);
        this.owner = owner;
        this.ownerName = ownerName == null ? "?" : ownerName;
        this.placedAt = placedAt;
    }

    public Object lock() {
        return lock;
    }

    public UUID id() {
        return id;
    }

    public BlockPos pos() {
        return pos;
    }

    public String type() {
        synchronized (lock) {
            return type;
        }
    }

    public void type(String type) {
        synchronized (lock) {
            this.type = type;
            dirty = true;
        }
    }

    public int level() {
        synchronized (lock) {
            return level;
        }
    }

    public void level(int level) {
        synchronized (lock) {
            this.level = Math.max(1, level);
            dirty = true;
        }
    }

    public UUID owner() {
        synchronized (lock) {
            return owner;
        }
    }

    public String ownerName() {
        synchronized (lock) {
            return ownerName;
        }
    }

    public void owner(UUID owner, String name) {
        synchronized (lock) {
            this.owner = owner;
            this.ownerName = name == null ? "?" : name;
            dirty = true;
        }
    }

    public long placedAt() {
        return placedAt;
    }

    /** Owner, trusted, or nobody else. Admin bypass is checked by callers. */
    public boolean canUse(UUID player) {
        synchronized (lock) {
            return player != null && (player.equals(owner) || trusted.contains(player));
        }
    }

    public Set<UUID> trusted() {
        synchronized (lock) {
            return new LinkedHashSet<>(trusted);
        }
    }

    public boolean trust(UUID player) {
        synchronized (lock) {
            boolean changed = trusted.add(player);
            dirty |= changed;
            return changed;
        }
    }

    public boolean untrust(UUID player) {
        synchronized (lock) {
            boolean changed = trusted.remove(player);
            dirty |= changed;
            return changed;
        }
    }

    /** The storage itself. Only touch it while holding {@link #lock()}. */
    public Ledger storage() {
        return storage;
    }

    public long xp() {
        synchronized (lock) {
            return xp;
        }
    }

    public void addXp(long amount) {
        if (amount <= 0) {
            return;
        }
        synchronized (lock) {
            xp += amount;
            dirty = true;
        }
    }

    public long takeXp(long max) {
        synchronized (lock) {
            long taken = Math.min(max, xp);
            xp -= taken;
            if (taken > 0) {
                dirty = true;
            }
            return taken;
        }
    }

    public FilterMode filterMode() {
        synchronized (lock) {
            return filterMode;
        }
    }

    public void filterMode(FilterMode mode) {
        synchronized (lock) {
            this.filterMode = mode == null ? FilterMode.OFF : mode;
            dirty = true;
        }
    }

    public List<String> filter() {
        synchronized (lock) {
            return new ArrayList<>(filter);
        }
    }

    public List<String> voidList() {
        synchronized (lock) {
            return new ArrayList<>(voidList);
        }
    }

    /** Adds a material name to the filter or void list if there is room. */
    public boolean addFilter(boolean toVoid, String material, int maxEntries) {
        synchronized (lock) {
            Set<String> target = toVoid ? voidList : filter;
            if (target.contains(material) || target.size() >= maxEntries) {
                return false;
            }
            target.add(material);
            dirty = true;
            return true;
        }
    }

    public boolean removeFilter(boolean fromVoid, String material) {
        synchronized (lock) {
            boolean changed = (fromVoid ? voidList : filter).remove(material);
            dirty |= changed;
            return changed;
        }
    }

    public void clearFilter(boolean voidList) {
        synchronized (lock) {
            (voidList ? this.voidList : this.filter).clear();
            dirty = true;
        }
    }

    /** True when the filter lets this material in. The void list is checked separately. */
    public boolean accepts(String material) {
        synchronized (lock) {
            return FilterRules.accepts(filterMode, filter, material);
        }
    }

    public boolean voids(String material) {
        synchronized (lock) {
            return voidList.contains(material);
        }
    }

    public List<BlockPos> links() {
        synchronized (lock) {
            return new ArrayList<>(links);
        }
    }

    public boolean addLink(BlockPos target) {
        synchronized (lock) {
            if (links.contains(target)) {
                return false;
            }
            links.add(target);
            dirty = true;
            return true;
        }
    }

    public boolean removeLink(BlockPos target) {
        synchronized (lock) {
            boolean changed = links.remove(target);
            dirty |= changed;
            return changed;
        }
    }

    /** Links in push order, starting after the one used last, so all links get a fair share. */
    public List<BlockPos> linksRotated() {
        synchronized (lock) {
            if (links.isEmpty()) {
                return List.of();
            }
            int size = links.size();
            int start = Math.floorMod(linkCursor, size);
            linkCursor = (start + 1) % size;
            List<BlockPos> ordered = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                ordered.add(links.get((start + i) % size));
            }
            return ordered;
        }
    }

    public boolean collect() {
        synchronized (lock) {
            return collect;
        }
    }

    public boolean autoSell() {
        synchronized (lock) {
            return autoSell;
        }
    }

    public boolean autoSmelt() {
        synchronized (lock) {
            return autoSmelt;
        }
    }

    public boolean pull() {
        synchronized (lock) {
            return pull;
        }
    }

    public void toggles(boolean collect, boolean autoSell, boolean autoSmelt, boolean pull) {
        synchronized (lock) {
            this.collect = collect;
            this.autoSell = autoSell;
            this.autoSmelt = autoSmelt;
            this.pull = pull;
            dirty = true;
        }
    }

    public long collected() {
        synchronized (lock) {
            return collected;
        }
    }

    public long sold() {
        synchronized (lock) {
            return sold;
        }
    }

    public double earned() {
        synchronized (lock) {
            return earned;
        }
    }

    public void countCollected(long amount) {
        synchronized (lock) {
            collected += amount;
            dirty = true;
        }
    }

    public void countSale(long items, double money) {
        synchronized (lock) {
            sold += items;
            earned += money;
            dirty = true;
        }
    }

    public void stats(long collected, long sold, double earned) {
        synchronized (lock) {
            this.collected = collected;
            this.sold = sold;
            this.earned = earned;
        }
    }

    public void loadFilter(FilterMode mode, Collection<String> filter, Collection<String> voidList) {
        synchronized (lock) {
            this.filterMode = mode == null ? FilterMode.OFF : mode;
            this.filter.clear();
            this.voidList.clear();
            if (filter != null) {
                this.filter.addAll(filter);
            }
            if (voidList != null) {
                this.voidList.addAll(voidList);
            }
        }
    }

    public void loadLinks(Collection<BlockPos> links) {
        synchronized (lock) {
            this.links.clear();
            if (links != null) {
                for (BlockPos link : links) {
                    if (link != null && !this.links.contains(link)) {
                        this.links.add(link);
                    }
                }
            }
        }
    }

    public void loadTrusted(Collection<UUID> trusted) {
        synchronized (lock) {
            this.trusted.clear();
            if (trusted != null) {
                this.trusted.addAll(trusted);
            }
        }
    }

    public void loadXp(long xp) {
        synchronized (lock) {
            this.xp = Math.max(0L, xp);
        }
    }

    public boolean dirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    public void clean() {
        dirty = false;
    }

    public boolean active() {
        return active;
    }

    public void active(boolean active) {
        this.active = active;
    }

    public boolean removed() {
        return removed;
    }

    public void markRemoved() {
        removed = true;
        active = false;
    }

    // Timers, only touched by the engine on the hopper's own region.
    public long nextTransfer() {
        return nextTransfer;
    }

    public void nextTransfer(long tick) {
        nextTransfer = tick;
    }

    public long nextSweep() {
        return nextSweep;
    }

    public void nextSweep(long tick) {
        nextSweep = tick;
    }

    public long nextSell() {
        return nextSell;
    }

    public void nextSell(long tick) {
        nextSell = tick;
    }
}
