package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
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

    private boolean deny(CommandSender s) {
        s.sendMessage(Component.text("Tidak punya izin.", NamedTextColor.RED));
        return true;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        boolean admin = sender.hasPermission("sihir.admin");

        switch (sub) {
            case "start" -> {
                if (!admin) return deny(sender);
                plugin.game().start(sender);
                return true;
            }
            case "stop" -> {
                if (!admin) return deny(sender);
                plugin.game().stop(sender);
                return true;
            }
            case "book" -> {
                if (!admin) return deny(sender);
                if (args.length < 2) { sender.sendMessage("Pakai: /sihir book <skill> [pemain]"); return true; }
                Skill s = plugin.skills().get(args[1].toLowerCase());
                if (s == null) { sender.sendMessage("Skill tidak ditemukan."); return true; }
                Player target = args.length >= 3 ? Bukkit.getPlayer(args[2]) : (sender instanceof Player sp ? sp : null);
                if (target == null) { sender.sendMessage("Pemain tidak ditemukan."); return true; }
                target.getInventory().addItem(plugin.books().create(s));
                sender.sendMessage("Buku " + s.displayName + " diberikan ke " + target.getName());
                return true;
            }
            case "bottle" -> {
                if (!admin) return deny(sender);
                Player target = args.length >= 2 ? Bukkit.getPlayer(args[1]) : (sender instanceof Player sp ? sp : null);
                if (target == null) { sender.sendMessage("Pemain tidak ditemukan."); return true; }
                target.getInventory().addItem(plugin.manaBottle().create());
                sender.sendMessage("Botol Mana diberikan ke " + target.getName());
                return true;
            }
            default -> { }
        }

        if (!(sender instanceof Player p)) { sender.sendMessage("Hanya untuk pemain."); return true; }
        switch (sub) {
            case "setcenter" -> {
                if (!admin) return deny(p);
                if (args.length >= 2 && args[1].equalsIgnoreCase("reset")) {
                    plugin.getConfig().set("game.center.world", "");
                    plugin.saveConfig();
                    p.sendMessage("Pusat arena dikembalikan ke spawn dunia.");
                    return true;
                }
                Location l = p.getLocation();
                plugin.getConfig().set("game.center.world", l.getWorld().getName());
                plugin.getConfig().set("game.center.x", Math.round(l.getX() * 10) / 10.0);
                plugin.getConfig().set("game.center.z", Math.round(l.getZ() * 10) / 10.0);
                plugin.saveConfig();
                p.sendMessage("Pusat arena diset di " + (int) l.getX() + ", " + (int) l.getZ() + " (" + l.getWorld().getName() + ").");
            }
            case "game" -> {
                if (!admin) return deny(p);
                plugin.gameGui().open(p);
            }
            case "settings" -> {
                if (!admin) return deny(p);
                plugin.gui().open(p);
            }
            case "wand" -> {
                if (!admin) return deny(p);
                ItemStack wand = new ItemStack(Material.BLAZE_ROD);
                wand.editMeta(m -> {
                    m.displayName(Component.text("Tongkat Sihir (admin)", NamedTextColor.LIGHT_PURPLE)
                            .decoration(TextDecoration.ITALIC, false));
                    m.getPersistentDataContainer().set(plugin.wandKey(), PersistentDataType.BYTE, (byte) 1);
                });
                p.getInventory().addItem(wand);
                p.sendMessage(Component.text("Klik kanan = pakai skill, Shift+klik kanan = ganti skill.", NamedTextColor.GRAY));
            }
            case "cast" -> {
                if (!admin) return deny(p);
                if (args.length < 2) { p.sendMessage("Pakai: /sihir cast <skill>"); return true; }
                if (!plugin.skills().cast(p, args[1].toLowerCase())) p.sendMessage("Skill gagal / tidak ditemukan.");
            }
            case "mana" -> p.sendMessage("Mana: " + (int) plugin.mana().get(p) + " / " + (int) plugin.mana().max());
            default -> p.sendMessage("Pakai: /sihir <start|stop|setcenter|game|settings|book|bottle|mana|wand|cast>");
        }
        return true;
    }
}
