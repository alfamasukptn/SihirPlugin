package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class SihirCommand implements CommandExecutor {
    private final SihirPlugin plugin;

    public SihirCommand(SihirPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Hanya untuk pemain."); return true; }
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        switch (sub) {
            case "wand" -> {
                ItemStack wand = new ItemStack(Material.BLAZE_ROD);
                wand.editMeta(m -> {
                    m.displayName(Component.text("Tongkat Sihir", NamedTextColor.LIGHT_PURPLE)
                            .decoration(TextDecoration.ITALIC, false));
                    m.getPersistentDataContainer().set(plugin.wandKey(), PersistentDataType.BYTE, (byte) 1);
                });
                p.getInventory().addItem(wand);
                p.sendMessage(Component.text("Klik kanan = pakai skill, Shift+klik kanan = ganti skill.", NamedTextColor.GRAY));
            }
            case "cast" -> {
                if (args.length < 2) { p.sendMessage("Pakai: /sihir cast <skill>"); return true; }
                if (!plugin.skills().cast(p, args[1].toLowerCase())) p.sendMessage("Skill gagal / tidak ditemukan.");
            }
            case "settings" -> {
                if (!p.hasPermission("sihir.admin")) { p.sendMessage("Tidak punya izin."); return true; }
                plugin.gui().open(p);
            }
            case "mana" -> p.sendMessage("Mana: " + (int) plugin.mana().get(p) + " / " + (int) plugin.mana().max());
            default -> p.sendMessage("Pakai: /sihir <wand|cast <skill>|settings|mana>");
        }
        return true;
    }
}
