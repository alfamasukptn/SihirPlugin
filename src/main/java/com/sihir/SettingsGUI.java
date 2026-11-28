package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class SettingsGUI implements Listener {
    private static final int SLOT_MAX = 46, SLOT_REGEN = 48, SLOT_LOOT = 50, SLOT_CLOSE = 52, SLOT_GAME = 53;

    private final SihirPlugin plugin;

    private static final class Holder implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    public SettingsGUI(SihirPlugin plugin) { this.plugin = plugin; }

    public void open(Player p) {
        Holder h = new Holder();
        h.inv = Bukkit.createInventory(h, 54, Component.text("Pengaturan Sihir"));
        render(h.inv);
        p.openInventory(h.inv);
    }

    private void render(Inventory inv) {
        inv.clear();
        FileConfiguration cfg = plugin.getConfig();
        int row = 0;
        for (Skill s : plugin.skills().all()) {
            if (row >= 5) break;
            String base = "skills." + s.id;
            int b = row * 9;
            boolean en = cfg.getBoolean(base + ".enabled", true);
            inv.setItem(b, item(en ? s.icon : Material.BARRIER, s.displayName,
                    en ? NamedTextColor.GREEN : NamedTextColor.RED,
                    "Status: " + (en ? "AKTIF" : "NONAKTIF"), "Klik untuk ubah"));
            inv.setItem(b + 2, item(Material.LAPIS_LAZULI, "Mana cost: " + fmt(cfg.getDouble(base + ".mana-cost")),
                    NamedTextColor.AQUA, "Kiri +1 / Kanan -1", "Shift = x5"));
            inv.setItem(b + 4, item(Material.CLOCK, "Cooldown: " + fmt(cfg.getDouble(base + ".cooldown")) + "s",
                    NamedTextColor.YELLOW, "Kiri +0.5 / Kanan -0.5", "Shift = x5"));
            inv.setItem(b + 6, item(Material.BLAZE_POWDER, "Power: " + fmt(cfg.getDouble(base + ".power")),
                    NamedTextColor.GOLD, "Kiri +0.1 / Kanan -0.1", "Shift = x5"));
            row++;
        }
        inv.setItem(SLOT_MAX, item(Material.EXPERIENCE_BOTTLE, "Mana maksimum: " + fmt(plugin.mana().max()),
                NamedTextColor.AQUA, "Kiri +5 / Kanan -5", "Batas keras: 100"));
        inv.setItem(SLOT_REGEN, item(Material.AMETHYST_SHARD,
                "Regen mana/detik: " + fmt(cfg.getDouble("mana.regen-per-second", 5)),
                NamedTextColor.LIGHT_PURPLE, "Kiri +0.5 / Kanan -0.5"));
        inv.setItem(SLOT_LOOT, item(Material.CHEST,
                "Peluang buku di chest: " + Math.round(cfg.getDouble("loot.chance", 0.15) * 100) + "%",
                NamedTextColor.GOLD, "Kiri +1% / Kanan -1%", "Shift = x5"));
        inv.setItem(SLOT_GAME, item(Material.DIAMOND_SWORD, "Pengaturan Game", NamedTextColor.GOLD,
                "Border, chest, countdown, dll"));
        inv.setItem(SLOT_CLOSE, item(Material.EMERALD, "Tutup", NamedTextColor.GREEN, "Perubahan tersimpan otomatis"));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getInventory()) return;
        if (!p.hasPermission("sihir.admin")) return;

        int slot = e.getSlot();
        int mult = e.isShiftClick() ? 5 : 1;
        int dir = e.isLeftClick() ? 1 : (e.isRightClick() ? -1 : 0);
        FileConfiguration cfg = plugin.getConfig();

        if (slot == SLOT_CLOSE) { p.closeInventory(); return; }
        if (slot == SLOT_GAME) { Bukkit.getScheduler().runTask(plugin, () -> plugin.gameGui().open(p)); return; }
        if (slot == SLOT_MAX && dir != 0) {
            cfg.set("mana.max", clamp(plugin.mana().max() + dir * 5 * mult, 10, ManaManager.HARD_CAP));
        } else if (slot == SLOT_REGEN && dir != 0) {
            cfg.set("mana.regen-per-second", clamp(cfg.getDouble("mana.regen-per-second", 5) + dir * 0.5 * mult, 0, 50));
        } else if (slot == SLOT_LOOT && dir != 0) {
            double v = cfg.getDouble("loot.chance", 0.15) + dir * 0.01 * mult;
            cfg.set("loot.chance", Math.round(Math.max(0, Math.min(1, v)) * 100.0) / 100.0);
        } else {
            int row = slot / 9, col = slot % 9;
            List<Skill> list = new ArrayList<>(plugin.skills().all());
            if (row < 5 && row < list.size()) {
                String base = "skills." + list.get(row).id;
                switch (col) {
                    case 0 -> cfg.set(base + ".enabled", !cfg.getBoolean(base + ".enabled", true));
                    case 2 -> { if (dir != 0) cfg.set(base + ".mana-cost", clamp(cfg.getDouble(base + ".mana-cost") + dir * mult, 0, 100)); }
                    case 4 -> { if (dir != 0) cfg.set(base + ".cooldown", clamp(cfg.getDouble(base + ".cooldown") + dir * 0.5 * mult, 0, 120)); }
                    case 6 -> { if (dir != 0) cfg.set(base + ".power", clamp(cfg.getDouble(base + ".power") + dir * 0.1 * mult, 0.1, 30)); }
                    default -> { return; }
                }
            } else return;
        }
        plugin.saveConfig();
        render(e.getInventory());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    private static double clamp(double v, double min, double max) {
        return Math.round(Math.max(min, Math.min(max, v)) * 10.0) / 10.0;
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format(Locale.US, "%.1f", v);
    }

    private ItemStack item(Material m, String name, NamedTextColor color, String... lore) {
        ItemStack it = new ItemStack(m);
        it.editMeta(meta -> {
            meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
            meta.lore(Arrays.stream(lore)
                    .map(l -> Component.text(l, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false))
                    .collect(Collectors.toList()));
        });
        return it;
    }
}
