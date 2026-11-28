package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

public class SkillManager {
    private final SihirPlugin plugin;
    private final ManaManager mana;
    private final LinkedHashMap<String, Skill> skills = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, String> selected = new HashMap<>();
    private final Map<UUID, Long> noFallUntil = new HashMap<>();

    public SkillManager(SihirPlugin plugin, ManaManager mana) {
        this.plugin = plugin;
        this.mana = mana;
        register(new Skills.WindDash(plugin));
        register(new Skills.WindJump(plugin));
        register(new Skills.StunSlam(plugin));
        register(new Skills.Blink(plugin));
        register(new Skills.GaleBurst(plugin));
    }

    private void register(Skill s) { skills.put(s.id, s); }

    public Collection<Skill> all() { return skills.values(); }
    public Skill get(String id) { return skills.get(id); }

    public String selected(Player p) {
        return selected.computeIfAbsent(p.getUniqueId(), k -> skills.keySet().iterator().next());
    }

    public void cycle(Player p) {
        List<String> ids = new ArrayList<>(skills.keySet());
        int i = (ids.indexOf(selected(p)) + 1) % ids.size();
        selected.put(p.getUniqueId(), ids.get(i));
        msg(p, "Skill dipilih: " + skills.get(ids.get(i)).displayName, NamedTextColor.YELLOW);
    }

    public void grantNoFall(Player p, int ticks) {
        noFallUntil.put(p.getUniqueId(), System.currentTimeMillis() + ticks * 50L);
    }

    public boolean hasNoFall(Player p) {
        Long t = noFallUntil.get(p.getUniqueId());
        return t != null && System.currentTimeMillis() < t;
    }

    public void cleanup(Player p) {
        cooldowns.remove(p.getUniqueId());
        selected.remove(p.getUniqueId());
        noFallUntil.remove(p.getUniqueId());
    }

    /** Dipanggil oleh wand, command, atau nanti oleh modul voice chat. */
    public boolean cast(Player p, String id) {
        Skill s = skills.get(id);
        if (s == null) return false;
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("skills." + id);
        if (c == null || !c.getBoolean("enabled", true)) {
            msg(p, s.displayName + " dinonaktifkan", NamedTextColor.RED);
            return false;
        }
        double cost = c.getDouble("mana-cost", 20);
        double cd = c.getDouble("cooldown", 3);
        double power = c.getDouble("power", 1);

        long now = System.currentTimeMillis();
        Map<String, Long> map = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        long until = map.getOrDefault(id, 0L);
        if (now < until) {
            msg(p, String.format(Locale.US, "%s cooldown %.1fs", s.displayName, (until - now) / 1000.0), NamedTextColor.RED);
            return false;
        }
        if (!mana.has(p, cost)) {
            msg(p, "Mana tidak cukup (butuh " + (int) cost + ")", NamedTextColor.RED);
            return false;
        }
        if (!s.cast(p, power)) return false;

        mana.consume(p, cost);
        map.put(id, now + (long) (cd * 1000));
        msg(p, s.displayName + "  -" + (int) cost + " mana", NamedTextColor.AQUA);
        return true;
    }

    private void msg(Player p, String text, NamedTextColor color) {
        p.sendActionBar(Component.text(text, color));
    }
}
