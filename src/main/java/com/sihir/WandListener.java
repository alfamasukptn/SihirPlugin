package com.sihir;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class WandListener implements Listener {
    private final SihirPlugin plugin;

    public WandListener(SihirPlugin plugin) { this.plugin = plugin; }

    public boolean isWand(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(plugin.wandKey(), PersistentDataType.BYTE);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!isWand(p.getInventory().getItemInMainHand())) return;
        if (!p.hasPermission("sihir.admin")) return; // tongkat hanya untuk admin/testing
        e.setCancelled(true);
        if (p.isSneaking()) plugin.skills().cycle(p);
        else plugin.skills().cast(p, plugin.skills().selected(p));
    }

    @EventHandler
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL
                && e.getEntity() instanceof Player p && plugin.skills().hasNoFall(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.mana().remove(e.getPlayer());
        plugin.books().forget(e.getPlayer().getUniqueId());
        plugin.skills().cleanup(e.getPlayer());
    }
}
