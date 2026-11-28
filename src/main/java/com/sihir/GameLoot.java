package com.sihir;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.*;
import java.util.function.Supplier;

/** Tabel loot berbobot untuk chest di arena. */
public class GameLoot {
    private record Entry(int weight, Supplier<ItemStack> supplier) {}

    private final SihirPlugin plugin;
    private final List<Entry> pool = new ArrayList<>();
    private int total = 0;
    private final Random rnd = new Random();

    public GameLoot(SihirPlugin plugin) {
        this.plugin = plugin;

        // Armor: chainmail (umum), iron, diamond (langka)
        Material[] chain = {Material.CHAINMAIL_HELMET, Material.CHAINMAIL_CHESTPLATE, Material.CHAINMAIL_LEGGINGS, Material.CHAINMAIL_BOOTS};
        Material[] iron = {Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS};
        Material[] diamond = {Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS};
        for (Material m : chain) add(4, m, 1, 1);
        for (Material m : iron) add(6, m, 1, 1);
        for (Material m : diamond) add(2, m, 1, 1);

        // Senjata
        add(10, Material.STONE_SWORD, 1, 1);
        add(7, Material.IRON_SWORD, 1, 1);
        add(2, Material.DIAMOND_SWORD, 1, 1);
        add(4, Material.IRON_AXE, 1, 1);
        add(7, Material.BOW, 1, 1);
        add(3, Material.CROSSBOW, 1, 1);
        add(10, Material.ARROW, 8, 16);
        add(6, Material.SHIELD, 1, 1);

        // Makanan
        add(12, Material.COOKED_BEEF, 3, 6);
        add(8, Material.BREAD, 3, 6);
        add(9, Material.GOLDEN_APPLE, 1, 2);
        add(6, Material.GOLDEN_CARROT, 3, 6);
        add(1, Material.ENCHANTED_GOLDEN_APPLE, 1, 1);

        // Utilitas
        add(12, Material.COBWEB, 3, 8);
        add(5, Material.WATER_BUCKET, 1, 1);
        add(2, Material.LAVA_BUCKET, 1, 1);
        add(4, Material.ENDER_PEARL, 1, 2);
        add(3, Material.TNT, 2, 4);
        add(2, Material.FLINT_AND_STEEL, 1, 1);
        add(6, Material.SNOWBALL, 8, 16);
        add(10, Material.COBBLESTONE, 16, 32);
        add(8, Material.OAK_PLANKS, 16, 32);
        add(3, Material.FISHING_ROD, 1, 1);
        add(1, Material.TOTEM_OF_UNDYING, 1, 1);

        // Ramuan lempar
        addCustom(5, () -> splash(PotionType.HEALING));
        addCustom(4, () -> splash(PotionType.SWIFTNESS));

        // Khas Sihir
        addCustom(14, () -> plugin.manaBottle().create());
        addCustom(14, () -> {
            List<Skill> enabled = new ArrayList<>();
            for (Skill s : plugin.skills().all()) {
                if (plugin.getConfig().getBoolean("skills." + s.id + ".enabled", true)) enabled.add(s);
            }
            if (enabled.isEmpty()) return new ItemStack(Material.ARROW, 8);
            return plugin.books().create(enabled.get(rnd.nextInt(enabled.size())));
        });
    }

    private ItemStack splash(PotionType type) {
        ItemStack it = new ItemStack(Material.SPLASH_POTION);
        it.editMeta(PotionMeta.class, m -> m.setBasePotionType(type));
        return it;
    }

    private void add(int weight, Material m, int min, int max) {
        addCustom(weight, () -> new ItemStack(m, min + rnd.nextInt(max - min + 1)));
    }

    private void addCustom(int weight, Supplier<ItemStack> s) {
        pool.add(new Entry(weight, s));
        total += weight;
    }

    private ItemStack roll() {
        int r = rnd.nextInt(total);
        for (Entry e : pool) {
            r -= e.weight();
            if (r < 0) return e.supplier().get();
        }
        return new ItemStack(Material.BREAD);
    }

    public void fill(Inventory inv) {
        int min = plugin.getConfig().getInt("game.items-per-chest-min", 3);
        int max = Math.max(min, plugin.getConfig().getInt("game.items-per-chest-max", 6));
        int n = min + rnd.nextInt(max - min + 1);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) slots.add(i);
        Collections.shuffle(slots, rnd);
        for (int i = 0; i < n && i < slots.size(); i++) inv.setItem(slots.get(i), roll());
    }
}
