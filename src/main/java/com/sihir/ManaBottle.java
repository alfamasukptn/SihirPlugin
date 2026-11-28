package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

import java.util.List;

/** "Botol Mana": botol air yang memulihkan mana saat diminum. */
public class ManaBottle implements Listener {
    public static final String NAME = "Botol Mana";

    private final SihirPlugin plugin;
    private final NamespacedKey key;

    public ManaBottle(SihirPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "mana_bottle");
    }

    private double restore() { return plugin.getConfig().getDouble("mana.bottle-restore", 40); }

    public ItemStack create() {
        ItemStack it = new ItemStack(Material.POTION);
        it.editMeta(PotionMeta.class, m -> {
            m.setBasePotionType(PotionType.WATER);
            m.setColor(Color.fromRGB(0x3FA7FF));
            m.displayName(Component.text(NAME, NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            m.lore(List.of(Component.text("Minum untuk memulihkan " + (int) restore() + " mana.", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)));
            m.setEnchantmentGlintOverride(true);
            m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        });
        return it;
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent e) {
        ItemStack item = e.getItem();
        if (!item.hasItemMeta() || !item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return;
        e.setReplacement(new ItemStack(Material.AIR)); // tidak meninggalkan botol kosong
        plugin.mana().add(e.getPlayer(), restore());
        e.getPlayer().sendActionBar(Component.text("+" + (int) restore() + " mana", NamedTextColor.AQUA));
        e.getPlayer().playSound(e.getPlayer().getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
    }
}
