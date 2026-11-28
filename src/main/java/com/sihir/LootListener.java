package com.sihir;

import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.LootGenerateEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class LootListener implements Listener {
    private final SihirPlugin plugin;

    public LootListener(SihirPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onLoot(LootGenerateEvent e) {
        NamespacedKey k = e.getLootTable().getKey();
        if (!k.getKey().startsWith("chests/")) return;
        double chance = plugin.getConfig().getDouble("loot.chance", 0.15);
        if (ThreadLocalRandom.current().nextDouble() >= chance) return;

        List<Skill> pool = new ArrayList<>();
        for (Skill s : plugin.skills().all()) {
            if (plugin.getConfig().getBoolean("skills." + s.id + ".enabled", true)) pool.add(s);
        }
        if (pool.isEmpty()) return;
        Skill pick = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        e.getLoot().add(plugin.books().create(pick));
    }
}
