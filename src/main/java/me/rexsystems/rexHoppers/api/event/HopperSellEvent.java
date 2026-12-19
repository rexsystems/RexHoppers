package me.rexsystems.rexHoppers.api.event;

import org.bukkit.Location;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Map;
import java.util.UUID;

/**
 * A hopper is about to sell items. Change the money to add boosters, or cancel the sale.
 * Called on the hopper's region thread (the main thread on Paper).
 */
public final class HopperSellEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID hopperId;
    private final UUID owner;
    private final Location location;
    private final String type;
    private final Map<String, Long> items;
    private final boolean automatic;
    private double money;
    private boolean cancelled;

    public HopperSellEvent(UUID hopperId, UUID owner, Location location, String type, Map<String, Long> items,
                           double money, boolean automatic) {
        super(false);
        this.hopperId = hopperId;
        this.owner = owner;
        this.location = location;
        this.type = type;
        this.items = Map.copyOf(items);
        this.money = money;
        this.automatic = automatic;
    }

    public UUID getHopperId() {
        return hopperId;
    }

    /** Who gets the money. */
    public UUID getOwner() {
        return owner;
    }

    public Location getLocation() {
        return location.clone();
    }

    public String getHopperType() {
        return type;
    }

    /** Material name (for plain items) or storage key, to amount. */
    public Map<String, Long> getItems() {
        return items;
    }

    public boolean isAutomatic() {
        return automatic;
    }

    public double getMoney() {
        return money;
    }

    public void setMoney(double money) {
        this.money = Math.max(0D, money);
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
