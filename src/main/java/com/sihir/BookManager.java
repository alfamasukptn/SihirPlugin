package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class BookManager {
    private final SihirPlugin plugin;
    private final NamespacedKey key;
    /** Cache buku milik tiap pemain, aman dibaca dari thread voice. */
    private final Map<UUID, Set<String>> cache = new ConcurrentHashMap<>();

    public BookManager(SihirPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "skill_book");
    }

    public ItemStack create(Skill s) {
        ItemStack it = new ItemStack(Material.BOOK);
        List<String> phrases = plugin.getConfig().getStringList("voice.phrases." + s.id);
        String say = phrases.isEmpty() ? s.displayName.toLowerCase() : phrases.get(0);
        it.editMeta(m -> {
            m.displayName(Component.text("Buku Sihir: " + s.displayName, NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false));
            m.lore(List.of(
                    Component.text("Ucapkan \"" + say + "\" lewat voice chat", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("untuk memakai skill ini.", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)));
            m.setEnchantmentGlintOverride(true);
            m.setMaxStackSize(1);
            m.getPersistentDataContainer().set(key, PersistentDataType.STRING, s.id);
        });
        return it;
    }

    public String skillOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    /** Hanya boleh dipanggil dari main thread. */
    public Set<String> owned(Player p) {
        Set<String> out = new HashSet<>();
        if ("hand".equalsIgnoreCase(plugin.getConfig().getString("book.location", "inventory"))) {
            String id = skillOf(p.getInventory().getItemInMainHand());
            if (id != null) out.add(id);
        } else {
            for (ItemStack it : p.getInventory().getContents()) {
                String id = skillOf(it);
                if (id != null) out.add(id);
            }
        }
        return out;
    }

    public boolean has(Player p, String skillId) { return owned(p).contains(skillId); }

    public Set<String> cached(UUID id) { return cache.getOrDefault(id, Set.of()); }

    public void forget(UUID id) { cache.remove(id); }

    public void startCache() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) cache.put(p.getUniqueId(), owned(p));
        }, 10L, 10L);
    }
}
