package me.rexsystems.rexHoppers.listener;

import me.rexsystems.rexHoppers.RexHoppers;
import me.rexsystems.rexHoppers.config.HopperType;
import me.rexsystems.rexHoppers.config.LevelSpec;
import me.rexsystems.rexHoppers.config.Settings;
import me.rexsystems.rexHoppers.hopper.BlockPos;
import me.rexsystems.rexHoppers.hopper.ContainerIO;
import me.rexsystems.rexHoppers.hopper.LinkSessions;
import me.rexsystems.rexHoppers.hopper.RexHopper;
import me.rexsystems.rexHoppers.util.Messages;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public final class InteractListener implements Listener {

    private final RexHoppers plugin;

    public InteractListener(RexHoppers plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        LinkSessions.Session session = plugin.links().get(player.getUniqueId());
        if (session != null) {
            event.setCancelled(true);
            link(event, player, block, session);
            return;
        }
        if (action != Action.RIGHT_CLICK_BLOCK || block.getType() != Material.HOPPER) {
            return;
        }
        RexHopper hopper = plugin.hoppers().at(BlockPos.of(block));
        if (hopper == null) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (player.isSneaking() && !hand.getType().isAir()) {
            return; // let players place blocks against the hopper
        }
        boolean denied = event.useInteractedBlock() == Event.Result.DENY;
        event.setCancelled(true);
        Settings settings = plugin.settings();
        if (!hopper.canUse(player.getUniqueId()) && !player.hasPermission("rexhoppers.bypass")) {
            if (!denied) {
                Messages.send(player, settings, "not-yours", Messages.vars("owner", hopper.ownerName()));
            }
            return;
        }
        if (!player.hasPermission("rexhoppers.use")) {
            Messages.send(player, settings, "no-permission");
            return;
        }
        plugin.menus().openMain(player, hopper);
    }

    private void link(PlayerInteractEvent event, Player player, Block block, LinkSessions.Session session) {
        Settings settings = plugin.settings();
        if (plugin.links().expired(session)) {
            plugin.links().end(player.getUniqueId());
            Messages.send(player, settings, "link-timeout");
            return;
        }
        RexHopper hopper = plugin.hoppers().byId(session.hopper());
        HopperType type = hopper == null ? null : settings.type(hopper.type());
        if (type == null) {
            plugin.links().end(player.getUniqueId());
            return;
        }
        LevelSpec spec = type.level(hopper.level());
        BlockPos target = BlockPos.of(block);
        if (target.equals(hopper.pos())) {
            Messages.send(player, settings, "link-self");
            return;
        }
        if (!target.sameWorld(hopper.pos())) {
            Messages.send(player, settings, "link-other-world");
            return;
        }
        double distance = Math.sqrt(target.distanceSquared(hopper.pos()));
        if (distance > spec.linkRange()) {
            Messages.send(player, settings, "link-too-far",
                    Messages.vars("distance", (int) Math.ceil(distance), "range", spec.linkRange()));
            return;
        }
        RexHopper otherHopper = plugin.hoppers().at(target);
        boolean holds = otherHopper != null ? settings.allowHopperLinks : ContainerIO.canHold(block);
        if (!holds) {
            Messages.send(player, settings, "link-not-container");
            return;
        }
        if (event.useInteractedBlock() == Event.Result.DENY && !player.hasPermission("rexhoppers.bypass")) {
            Messages.send(player, settings, "link-denied");
            return;
        }
        if (otherHopper != null && !otherHopper.canUse(player.getUniqueId()) && !player.hasPermission("rexhoppers.bypass")) {
            Messages.send(player, settings, "link-denied");
            return;
        }
        if (hopper.links().contains(target)) {
            Messages.send(player, settings, "link-exists");
            return;
        }
        if (hopper.links().size() >= spec.links()) {
            plugin.links().end(player.getUniqueId());
            Messages.send(player, settings, "link-full");
            return;
        }
        hopper.addLink(target);
        plugin.links().end(player.getUniqueId());
        plugin.saveNow(hopper);
        Messages.send(player, settings, "link-added", Messages.vars("location", target.pretty()));
        if (settings.linkParticles) {
            line(block.getLocation().add(0.5, 0.5, 0.5), hopper.pos().toLocation(block.getWorld()).add(0.5, 0.5, 0.5), player);
        }
    }

    private static void line(Location from, Location to, Player viewer) {
        Vector step = to.toVector().subtract(from.toVector());
        double length = step.length();
        if (length <= 0) {
            return;
        }
        int points = (int) Math.min(64, Math.max(4, length * 2));
        step.multiply(1.0 / points);
        Location point = from.clone();
        for (int i = 0; i <= points; i++) {
            viewer.spawnParticle(Particle.HAPPY_VILLAGER, point, 1, 0, 0, 0, 0);
            point.add(step);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.links().end(event.getPlayer().getUniqueId());
    }
}
