package me.rexsystems.rexHoppers.hopper;

import me.rexsystems.rexHoppers.config.CollectMode;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * Where every hopper is. All maps are concurrent: on Folia, region threads, the global thread
 * and the storage thread all read them. Lookups by block and by chunk are O(1).
 */
public final class HopperManager {

    private final Supplier<Settings> settings;

    private final Map<BlockPos, RexHopper> byPos = new ConcurrentHashMap<>();
    private final Map<UUID, RexHopper> byId = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> byOwner = new ConcurrentHashMap<>();
    /** world -> chunk -> hoppers standing in it. */
    private final Map<String, Map<Long, List<RexHopper>>> byChunk = new ConcurrentHashMap<>();
    /** world -> chunk -> collecting hoppers whose area covers it. */
    private final Map<String, Map<Long, List<RexHopper>>> coverage = new ConcurrentHashMap<>();
    /** hopper id -> chunks it is listed under in {@link #coverage}, to undo it. */
    private final Map<UUID, List<Long>> coveredBy = new ConcurrentHashMap<>();
    /** world -> loaded chunks that hold at least one hopper. */
    private final Map<String, Set<Long>> activeChunks = new ConcurrentHashMap<>();

    public HopperManager(Supplier<Settings> settings) {
        this.settings = settings;
    }

    public void register(RexHopper hopper) {
        RexHopper old = byPos.put(hopper.pos(), hopper);
        if (old != null && old != hopper) {
            unregister(old);
            byPos.put(hopper.pos(), hopper);
        }
        byId.put(hopper.id(), hopper);
        UUID owner = hopper.owner();
        if (owner != null) {
            byOwner.computeIfAbsent(owner, key -> ConcurrentHashMap.newKeySet()).add(hopper.id());
        }
        byChunk.computeIfAbsent(hopper.pos().world(), key -> new ConcurrentHashMap<>())
                .computeIfAbsent(hopper.pos().chunkKey(), key -> new CopyOnWriteArrayList<>())
                .add(hopper);
        refresh(hopper);
    }

    public void unregister(RexHopper hopper) {
        hopper.markRemoved();
        byPos.remove(hopper.pos(), hopper);
        byId.remove(hopper.id(), hopper);
        UUID owner = hopper.owner();
        if (owner != null) {
            Set<UUID> owned = byOwner.get(owner);
            if (owned != null) {
                owned.remove(hopper.id());
            }
        }
        Map<Long, List<RexHopper>> chunks = byChunk.get(hopper.pos().world());
        if (chunks != null) {
            List<RexHopper> list = chunks.get(hopper.pos().chunkKey());
            if (list != null) {
                list.remove(hopper);
                if (list.isEmpty()) {
                    chunks.remove(hopper.pos().chunkKey(), list);
                    Set<Long> active = activeChunks.get(hopper.pos().world());
                    if (active != null) {
                        active.remove(hopper.pos().chunkKey());
                    }
                }
            }
        }
        uncover(hopper);
    }

    /** Re-applies level data: storage size and the collecting area. Call after a type or level change. */
    public void refresh(RexHopper hopper) {
        Settings current = settings.get();
        HopperType type = current.type(hopper.type());
        uncover(hopper);
        if (type == null) {
            return;
        }
        LevelSpec spec = type.level(hopper.level());
        synchronized (hopper.lock()) {
            hopper.storage().capacity(spec.storage());
        }
        if (!type.collects()) {
            return;
        }
        BlockPos pos = hopper.pos();
        List<Long> chunks = new ArrayList<>();
        if (type.collect() == CollectMode.CHUNK) {
            chunks.add(pos.chunkKey());
        } else {
            int radius = spec.radius();
            for (int cx = (pos.x() - radius) >> 4; cx <= (pos.x() + radius) >> 4; cx++) {
                for (int cz = (pos.z() - radius) >> 4; cz <= (pos.z() + radius) >> 4; cz++) {
                    chunks.add(ChunkKeys.key(cx, cz));
                }
            }
        }
        Map<Long, List<RexHopper>> world = coverage.computeIfAbsent(pos.world(), key -> new ConcurrentHashMap<>());
        for (long chunk : chunks) {
            world.computeIfAbsent(chunk, key -> new CopyOnWriteArrayList<>()).add(hopper);
        }
        coveredBy.put(hopper.id(), chunks);
    }

    private void uncover(RexHopper hopper) {
        List<Long> chunks = coveredBy.remove(hopper.id());
        if (chunks == null) {
            return;
        }
        Map<Long, List<RexHopper>> world = coverage.get(hopper.pos().world());
        if (world == null) {
            return;
        }
        for (long chunk : chunks) {
            List<RexHopper> list = world.get(chunk);
            if (list != null) {
                list.remove(hopper);
                if (list.isEmpty()) {
                    world.remove(chunk, list);
                }
            }
        }
    }

    public RexHopper at(BlockPos pos) {
        return pos == null ? null : byPos.get(pos);
    }

    public RexHopper byId(UUID id) {
        return id == null ? null : byId.get(id);
    }

    public Collection<RexHopper> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int size() {
        return byId.size();
    }

    public List<RexHopper> owned(UUID owner) {
        Set<UUID> ids = owner == null ? null : byOwner.get(owner);
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<RexHopper> result = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            RexHopper hopper = byId.get(id);
            if (hopper != null) {
                result.add(hopper);
            }
        }
        result.sort((a, b) -> Long.compare(a.placedAt(), b.placedAt()));
        return result;
    }

    public int countOwned(UUID owner, String type) {
        int count = 0;
        for (RexHopper hopper : owned(owner)) {
            if (type == null || type.equals(hopper.type())) {
                count++;
            }
        }
        return count;
    }

    public int countInChunk(String world, long chunk, String type) {
        int count = 0;
        for (RexHopper hopper : inChunk(world, chunk)) {
            if (type.equals(hopper.type())) {
                count++;
            }
        }
        return count;
    }

    public List<RexHopper> inChunk(String world, long chunk) {
        Map<Long, List<RexHopper>> chunks = byChunk.get(world);
        if (chunks == null) {
            return List.of();
        }
        List<RexHopper> list = chunks.get(chunk);
        return list == null ? List.of() : list;
    }

    /** Collecting hoppers whose area includes this chunk. */
    public List<RexHopper> collectors(String world, long chunk) {
        Map<Long, List<RexHopper>> chunks = coverage.get(world);
        if (chunks == null) {
            return List.of();
        }
        List<RexHopper> list = chunks.get(chunk);
        return list == null ? List.of() : list;
    }

    /** Chunks (per world) that hold hoppers, loaded or not. */
    public Map<String, Set<Long>> chunksWithHoppers() {
        Map<String, Set<Long>> result = new java.util.HashMap<>();
        for (Map.Entry<String, Map<Long, List<RexHopper>>> entry : byChunk.entrySet()) {
            result.put(entry.getKey(), new java.util.HashSet<>(entry.getValue().keySet()));
        }
        return result;
    }

    public void chunkActive(String world, long chunk, boolean active) {
        if (active) {
            activeChunks.computeIfAbsent(world, key -> ConcurrentHashMap.newKeySet()).add(chunk);
        } else {
            Set<Long> set = activeChunks.get(world);
            if (set != null) {
                set.remove(chunk);
            }
        }
        for (RexHopper hopper : inChunk(world, chunk)) {
            hopper.active(active);
        }
    }

    public Map<String, Set<Long>> activeChunks() {
        return activeChunks;
    }

    public int activeChunkCount() {
        int count = 0;
        for (Set<Long> set : activeChunks.values()) {
            count += set.size();
        }
        return count;
    }

    public void clear() {
        byPos.clear();
        byId.clear();
        byOwner.clear();
        byChunk.clear();
        coverage.clear();
        coveredBy.clear();
        activeChunks.clear();
    }
}
