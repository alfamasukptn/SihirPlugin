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

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** GUI pengaturan minigame: /sihir game */
public class GameSettingsGUI implements Listener {
    private record S(String path, String name, Material icon, double step, double min, double max, boolean isInt, String unit) {}

    private static final List<S> SETTINGS = List.of(
            new S("game.min-players", "Pemain minimum", Material.PLAYER_HEAD, 1, 1, 100, true, ""),
            new S("game.countdown", "Hitung mundur", Material.CLOCK, 1, 3, 60, true, "s"),
            new S("game.grace-seconds", "Masa tanpa PvP", Material.SHIELD, 10, 0, 600, true, "s"),
            new S("game.chest-count", "Jumlah chest awal", Material.CHEST, 5, 5, 300, true, ""),
            new S("game.extra-chests-per-phase", "Chest baru tiap fase", Material.ENDER_CHEST, 5, 0, 100, true, ""),
            new S("game.border.start-size", "Ukuran border awal", Material.FILLED_MAP, 50, 100, 2000, true, " blok"),
            new S("game.border.final-size", "Ukuran border akhir", Material.MAP, 10, 10, 500, true, " blok"),
            new S("game.border.phases", "Jumlah fase menyempit", Material.COMPASS, 1, 1, 20, true, ""),
            new S("game.border.wait-seconds", "Jeda antar penyempitan", Material.REPEATER, 10, 5, 600, true, "s"),
            new S("game.border.shrink-seconds", "Lama tiap penyempitan", Material.PISTON, 10, 5, 600, true, "s"),
            new S("game.border.damage", "Damage border / detik", Material.WITHER_ROSE, 0.5, 0, 20, false, ""),
            new S("mana.bottle-restore", "Mana per Botol Mana", Material.POTION, 5, 5, 100, true, ""));

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23};
    private static final int SLOT_START = 38, SLOT_BACK = 40, SLOT_STOP = 42;

    private final SihirPlugin plugin;

    private static final class Holder implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    public GameSettingsGUI(SihirPlugin plugin) { this.plugin = plugin; }

    public void open(Player p) {
        Holder h = new Holder();
        h.inv = Bukkit.createInventory(h, 45, Component.text("Pengaturan Game"));
        render(h.inv);
        p.openInventory(h.inv);
    }

    private void render(Inventory inv) {
        inv.clear();
        FileConfiguration cfg = plugin.getConfig();
        for (int i = 0; i < SETTINGS.size(); i++) {
            S s = SETTINGS.get(i);
            inv.setItem(SLOTS[i], item(s.icon(), s.name() + ": " + fmt(cfg.getDouble(s.path())) + s.unit(),
                    NamedTextColor.AQUA, "Kiri +" + fmt(s.step()) + " / Kanan -" + fmt(s.step()), "Shift = x5"));
        }
        inv.setItem(SLOT_START, item(Material.EMERALD_BLOCK, "MULAI GAME", NamedTextColor.GREEN,
                "Semua pemain online ikut", "(kecuali yang spectator)"));
        inv.setItem(SLOT_BACK, item(Material.ARROW, "Kembali ke pengaturan skill", NamedTextColor.YELLOW));
        inv.setItem(SLOT_STOP, item(Material.REDSTONE_BLOCK, "HENTIKAN GAME", NamedTextColor.RED));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getInventory()) return;
        if (!p.hasPermission("sihir.admin")) return;

        int slot = e.getSlot();
        if (slot == SLOT_START) { p.closeInventory(); plugin.game().start(p); return; }
        if (slot == SLOT_STOP) { p.closeInventory(); plugin.game().stop(p); return; }
        if (slot == SLOT_BACK) { Bukkit.getScheduler().runTask(plugin, () -> plugin.gui().open(p)); return; }

        int mult = e.isShiftClick() ? 5 : 1;
        int dir = e.isLeftClick() ? 1 : (e.isRightClick() ? -1 : 0);
        if (dir == 0) return;
        FileConfiguration cfg = plugin.getConfig();
        for (int i = 0; i < SETTINGS.size(); i++) {
            if (SLOTS[i] != slot) continue;
            S s = SETTINGS.get(i);
            double v = cfg.getDouble(s.path()) + dir * s.step() * mult;
            v = Math.max(s.min(), Math.min(s.max(), v));
            if (s.isInt()) cfg.set(s.path(), (int) Math.round(v));
            else cfg.set(s.path(), Math.round(v * 10.0) / 10.0);
            plugin.saveConfig();
            render(e.getInventory());
            break;
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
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
