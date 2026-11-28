package com.sihir;

import org.bukkit.Material;
import org.bukkit.entity.Player;

public abstract class Skill {
    public final String id;
    public final String displayName;
    public final Material icon;
    protected final SihirPlugin plugin;

    protected Skill(SihirPlugin plugin, String id, String displayName, Material icon) {
        this.plugin = plugin;
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
    }

    /** @return true jika skill berhasil dipakai (mana & cooldown hanya dipotong jika true) */
    public abstract boolean cast(Player p, double power);
}
