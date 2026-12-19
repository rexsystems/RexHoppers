package me.rexsystems.rexHoppers.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import me.rexsystems.rexHoppers.config.FilterMode;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.RexHopper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Turns a hopper into a row and back. Everything but position, type, level and owner goes in one JSON column. */
public final class HopperCodec {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private HopperCodec() {
    }

    /** The JSON column. Field names are short on purpose: there can be many rows. */
    static final class Data {
        int v = 1;
        List<String> trusted = new ArrayList<>();
        Map<String, Long> storage = new LinkedHashMap<>();
        long xp;
        String filterMode = "OFF";
        List<String> filter = new ArrayList<>();
        List<String> voids = new ArrayList<>();
        List<String> links = new ArrayList<>();
        boolean collect = true;
        boolean autoSell = true;
        boolean autoSmelt = true;
        boolean pull = true;
        long collected;
        long sold;
        double earned;
    }

    public static HopperRow toRow(RexHopper hopper) {
        Data data = new Data();
        String type;
        int level;
        UUID owner;
        String ownerName;
        synchronized (hopper.lock()) {
            type = hopper.type();
            level = hopper.level();
            owner = hopper.owner();
            ownerName = hopper.ownerName();
            for (UUID trusted : hopper.trusted()) {
                data.trusted.add(trusted.toString());
            }
            data.storage.putAll(hopper.storage().snapshot());
            data.xp = hopper.xp();
            data.filterMode = hopper.filterMode().name();
            data.filter.addAll(hopper.filter());
            data.voids.addAll(hopper.voidList());
            for (BlockPos link : hopper.links()) {
                data.links.add(link.serialize());
            }
            data.collect = hopper.collect();
            data.autoSell = hopper.autoSell();
            data.autoSmelt = hopper.autoSmelt();
            data.pull = hopper.pull();
            data.collected = hopper.collected();
            data.sold = hopper.sold();
            data.earned = hopper.earned();
        }
        BlockPos pos = hopper.pos();
        return new HopperRow(hopper.id().toString(), pos.world(), pos.x(), pos.y(), pos.z(), type, level,
                owner == null ? "" : owner.toString(), ownerName, GSON.toJson(data), hopper.placedAt());
    }

    /** Builds a hopper from a row; returns null for rows that are broken beyond use. */
    public static RexHopper fromRow(HopperRow row) {
        UUID id = uuid(row.id());
        if (id == null || row.world() == null || row.type() == null) {
            return null;
        }
        RexHopper hopper = new RexHopper(id, new BlockPos(row.world(), row.x(), row.y(), row.z()),
                row.type(), row.level(), uuid(row.owner()), row.ownerName(), row.placedAt());
        Data data = parse(row.data());
        List<UUID> trusted = new ArrayList<>();
        for (String value : data.trusted) {
            UUID uuid = uuid(value);
            if (uuid != null) {
                trusted.add(uuid);
            }
        }
        hopper.loadTrusted(trusted);
        List<BlockPos> links = new ArrayList<>();
        for (String value : data.links) {
            BlockPos pos = BlockPos.parse(value);
            if (pos != null) {
                links.add(pos);
            }
        }
        hopper.loadLinks(links);
        hopper.loadFilter(FilterMode.parse(data.filterMode, FilterMode.OFF), data.filter, data.voids);
        hopper.loadXp(data.xp);
        hopper.toggles(data.collect, data.autoSell, data.autoSmelt, data.pull);
        hopper.stats(data.collected, data.sold, data.earned);
        synchronized (hopper.lock()) {
            hopper.storage().load(data.storage);
        }
        hopper.clean();
        return hopper;
    }

    static Data parse(String json) {
        if (json == null || json.isBlank()) {
            return new Data();
        }
        try {
            Data data = GSON.fromJson(json, Data.class);
            if (data == null) {
                return new Data();
            }
            if (data.trusted == null) data.trusted = new ArrayList<>();
            if (data.storage == null) data.storage = new LinkedHashMap<>();
            if (data.filter == null) data.filter = new ArrayList<>();
            if (data.voids == null) data.voids = new ArrayList<>();
            if (data.links == null) data.links = new ArrayList<>();
            return data;
        } catch (JsonSyntaxException failure) {
            return new Data();
        }
    }

    private static UUID uuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException failure) {
            return null;
        }
    }
}
