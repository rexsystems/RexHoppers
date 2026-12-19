package me.rexsystems.rexHoppers.hook;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.math.BigDecimal;

public final class VaultHook {

    private VaultHook() {
    }

    public static Economy economy() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            return null;
        }
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        return registration == null ? null : registration.getProvider();
    }

    public static boolean available() {
        return economy() != null;
    }

    public static boolean has(OfflinePlayer player, BigDecimal amount) {
        Economy economy = economy();
        return economy != null && player != null && economy.has(player, amount.doubleValue());
    }

    public static boolean withdraw(OfflinePlayer player, BigDecimal amount) {
        Economy economy = economy();
        if (economy == null || player == null || amount == null) {
            return false;
        }
        if (amount.signum() <= 0) {
            return true;
        }
        double value = amount.doubleValue();
        if (!economy.has(player, value)) {
            return false;
        }
        EconomyResponse response = economy.withdrawPlayer(player, value);
        return response != null && response.transactionSuccess();
    }

    public static BigDecimal balance(OfflinePlayer player) {
        Economy economy = economy();
        if (economy == null || player == null) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(economy.getBalance(player));
    }

    /** Uses the economy plugin's own money format, or a plain number when there is none. */
    public static String format(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        Economy economy = economy();
        if (economy != null) {
            try {
                return economy.format(value.doubleValue());
            } catch (Throwable ignored) {
                // Fall through to the plain number.
            }
        }
        return plain(value);
    }

    public static String plain(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount.stripTrailingZeros();
        if (value.scale() < 0) {
            value = value.setScale(0);
        }
        return value.toPlainString();
    }

    public static boolean deposit(OfflinePlayer player, BigDecimal amount) {
        Economy economy = economy();
        if (economy == null || player == null || amount == null) {
            return false;
        }
        if (amount.signum() <= 0) {
            return true;
        }
        EconomyResponse response = economy.depositPlayer(player, amount.doubleValue());
        return response != null && response.transactionSuccess();
    }
}
