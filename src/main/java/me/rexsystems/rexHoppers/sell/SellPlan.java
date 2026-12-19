package me.rexsystems.rexHoppers.sell;

import java.util.LinkedHashMap;
import java.util.Map;

/** What a sale would take out of storage and what it pays. Pure, so it can be tested. */
public final class SellPlan {

    private final Map<String, Long> amounts = new LinkedHashMap<>();
    private final Map<String, Double> unitPrices = new LinkedHashMap<>();
    private double money;
    private long items;
    private double multiplier = 1D;

    public void add(String key, long amount, double unitPrice, double multiplier) {
        if (amount <= 0 || unitPrice <= 0D) {
            return;
        }
        amounts.merge(key, amount, Long::sum);
        unitPrices.put(key, unitPrice);
        this.multiplier = multiplier;
        money += amount * unitPrice * multiplier;
        items += amount;
    }

    public boolean isEmpty() {
        return items <= 0;
    }

    public Map<String, Long> amounts() {
        return amounts;
    }

    public double unitPrice(String key) {
        Double price = unitPrices.get(key);
        return price == null ? 0D : price;
    }

    public double multiplier() {
        return multiplier;
    }

    public double money() {
        return money;
    }

    public long items() {
        return items;
    }

    /** Rounds money down to cents, so repeated small sales never create money from rounding. */
    public static double cents(double value) {
        if (!Double.isFinite(value) || value <= 0D) {
            return 0D;
        }
        return Math.floor(value * 100D + 1e-6) / 100D;
    }
}
