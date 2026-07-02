package io.github.qqgroupauth;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class AuthListener implements Listener {
    private final QqGroupAuthPlugin plugin;

    public AuthListener(QqGroupAuthPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.sessions().logout(event.getPlayer().getUniqueId());
        Text.send(plugin, event.getPlayer(), "need-login");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.sessions().logout(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onMove(PlayerMoveEvent event) {
        if (!plugin.settings().freezeBeforeLogin || authed(event.getPlayer().getUniqueId())) {
            return;
        }
        if (event.getFrom().getBlockX() != event.getTo().getBlockX()
                || event.getFrom().getBlockY() != event.getTo().getBlockY()
                || event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            event.setTo(event.getFrom());
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (authed(event.getPlayer().getUniqueId())) {
            return;
        }
        String command = event.getMessage().toLowerCase();
        boolean allowed = plugin.settings().allowedCommandsBeforeLogin.stream().anyMatch(command::startsWith);
        if (!allowed) {
            event.setCancelled(true);
            Text.send(plugin, event.getPlayer(), "need-login");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!authed(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            Text.send(plugin, event.getPlayer(), "need-login");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (!authed(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            Text.send(plugin, event.getPlayer(), "need-login");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        if (!authed(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            Text.send(plugin, event.getPlayer(), "need-login");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent event) {
        if (!authed(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            Text.send(plugin, event.getPlayer(), "need-login");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onInventory(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof org.bukkit.entity.Player player && !authed(player.getUniqueId())) {
            event.setCancelled(true);
            Text.send(plugin, player, "need-login");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof org.bukkit.entity.Player player && !authed(player.getUniqueId())) {
            event.setCancelled(true);
            Text.send(plugin, player, "need-login");
        }
    }

    private boolean authed(java.util.UUID uuid) {
        return plugin.sessions().isLoggedIn(uuid);
    }
}
