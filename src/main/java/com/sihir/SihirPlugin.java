package com.sihir;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class SihirPlugin extends JavaPlugin {
    private ManaManager mana;
    private SkillManager skills;
    private SettingsGUI gui;
    private NamespacedKey wandKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wandKey = new NamespacedKey(this, "wand");
        mana = new ManaManager(this);
        skills = new SkillManager(this, mana);
        gui = new SettingsGUI(this);

        getServer().getPluginManager().registerEvents(new WandListener(this), this);
        getServer().getPluginManager().registerEvents(gui, this);
        getCommand("sihir").setExecutor(new SihirCommand(this));
        mana.start();
    }

    @Override
    public void onDisable() {
        mana.shutdown();
    }

    public ManaManager mana() { return mana; }
    public SkillManager skills() { return skills; }
    public SettingsGUI gui() { return gui; }
    public NamespacedKey wandKey() { return wandKey; }
}
