package me.rexsystems.rexHoppers.hopper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Virtual storage: item key to amount, with a total capacity. Not thread safe on its own;
 * {@link RexHopper} guards it with its own lock.
 */
public final class Ledger {

    private final LinkedHashMap<String, Long> amounts = new LinkedHashMap<>();
    private long total;
    private long capacity;

    public Ledger(long capacity) {
        this.capacity = Math.max(0L, capacity);
    }

    public long capacity() {
        return capacity;
    }

    public void capacity(long capacity) {
        this.capacity = Math.max(0L, capacity);
    }

    public long total() {
        return total;
    }

    public long free() {
        return Math.max(0L, capacity - total);
    }

    public boolean isEmpty() {
        return total <= 0L;
    }

    public int kinds() {
        return amounts.size();
    }

    public long amount(String key) {
        Long value = amounts.get(key);
        return value == null ? 0L : value;
    }

    /** Adds as much as fits and returns how much was taken. */
    public long add(String key, long amount) {
        if (key == null || amount <= 0L) {
            return 0L;
        }
        long accepted = Math.min(amount, free());
        if (accepted <= 0L) {
            return 0L;
        }
        amounts.merge(key, accepted, Long::sum);
        total += accepted;
        return accepted;
    }

    /** Adds even past the capacity, for putting back items that could not be moved. */
    public void forceAdd(String key, long amount) {
        if (key == null || amount <= 0L) {
            return;
        }
        amounts.merge(key, amount, Long::sum);
        total += amount;
    }

    /** Removes up to {@code amount} and returns how much was removed. */
    public long remove(String key, long amount) {
        if (key == null || amount <= 0L) {
            return 0L;
        }
        Long current = amounts.get(key);
        if (current == null) {
            return 0L;
        }
        long removed = Math.min(current, amount);
        long left = current - removed;
        if (left <= 0L) {
            amounts.remove(key);
        } else {
            amounts.put(key, left);
        }
        total -= removed;
        return removed;
    }

    public long removeAll(String key) {
        return remove(key, amount(key));
    }

    public void clear() {
        amounts.clear();
        total = 0L;
    }

    /** Keys in insertion order. A copy, safe to change the ledger while walking it. */
    public List<String> keys() {
        return new ArrayList<>(amounts.keySet());
    }

    public Map<String, Long> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(amounts));
    }

    /** Moves the first key to the back so pushes rotate between item kinds. */
    public void rotate() {
        Iterator<Map.Entry<String, Long>> iterator = amounts.entrySet().iterator();
        if (!iterator.hasNext() || amounts.size() < 2) {
            return;
        }
        Map.Entry<String, Long> first = iterator.next();
        iterator.remove();
        amounts.put(first.getKey(), first.getValue());
    }

    public void load(Map<String, Long> values) {
        clear();
        if (values == null) {
            return;
        }
        for (Map.Entry<String, Long> entry : values.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                forceAdd(entry.getKey(), entry.getValue());
            }
        }
    }
}
