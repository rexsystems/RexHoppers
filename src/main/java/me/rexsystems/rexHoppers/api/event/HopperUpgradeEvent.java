package me.rexsystems.rexHoppers.api.event;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

import java.util.UUID;

/** A player is about to upgrade a hopper. Called before anything is paid; cancel to stop it. */
public final class HopperUpgradeEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID hopperId;
    private final Location location;
    private final String type;
    private final int fromLevel;
    private final int toLevel;
    private boolean cancelled;

    public HopperUpgradeEvent(Player player, UUID hopperId, Location location, String type, int fromLevel, int toLevel) {
        super(player);
        this.hopperId = hopperId;
        this.location = location;
        this.type = type;
        this.fromLevel = fromLevel;
        this.toLevel = toLevel;
    }

    public UUID getHopperId() {
        return hopperId;
    }

    public Location getLocation() {
        return location.clone();
    }

    public String getHopperType() {
        return type;
    }

    public int getFromLevel() {
        return fromLevel;
    }

    public int getToLevel() {
        return toLevel;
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
