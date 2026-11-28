package com.sihir;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class ManaManager {
    public static final double HARD_CAP = 100.0;

    private final SihirPlugin plugin;
    private final Map<UUID, Double> mana = new HashMap<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private BukkitTask task;

    public ManaManager(SihirPlugin plugin) { this.plugin = plugin; }

    public double max() {
        return Math.max(1, Math.min(HARD_CAP, plugin.getConfig().getDouble("mana.max", 100)));
    }

    public double get(Player p) {
        return mana.computeIfAbsent(p.getUniqueId(), k -> max());
    }

    public boolean has(Player p, double cost) { return get(p) >= cost; }

    public void consume(Player p, double cost) {
        mana.put(p.getUniqueId(), Math.max(0, get(p) - cost));
        update(p);
    }

    public void add(Player p, double amount) {
        mana.put(p.getUniqueId(), Math.min(max(), get(p) + amount));
        update(p);
    }

    public void fill(Player p) {
        mana.put(p.getUniqueId(), max());
        update(p);
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            double regen = plugin.getConfig().getDouble("mana.regen-per-second", 5.0) * 0.25; // tiap 5 tick
            double max = max();
            for (Player p : Bukkit.getOnlinePlayers()) {
                double now = Math.min(max, get(p) + regen);
                mana.put(p.getUniqueId(), now);
                update(p);
            }
            // buang bar milik pemain yang sudah offline
            Iterator<UUID> it = bars.keySet().iterator();
            while (it.hasNext()) {
                UUID id = it.next();
                if (Bukkit.getPlayer(id) == null) it.remove();
            }
        }, 5L, 5L);
    }

    private void update(Player p) {
        BossBar bar = bars.computeIfAbsent(p.getUniqueId(), k -> {
            BossBar b = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.BLUE, BossBar.Overlay.NOTCHED_10);
            p.showBossBar(b);
            return b;
        });
        double max = max();
        double cur = Math.min(max, get(p));
        bar.progress((float) Math.max(0, Math.min(1, cur / max)));
        bar.name(Component.text("Mana: " + (int) cur + " / " + (int) max, NamedTextColor.AQUA));
    }

    public void remove(Player p) {
        BossBar b = bars.remove(p.getUniqueId());
        if (b != null) p.hideBossBar(b);
        mana.remove(p.getUniqueId());
    }

    public void shutdown() {
        if (task != null) task.cancel();
        for (Player p : Bukkit.getOnlinePlayers()) remove(p);
    }
}
