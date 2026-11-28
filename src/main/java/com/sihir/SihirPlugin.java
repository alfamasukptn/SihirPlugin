package com.sihir;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class SihirPlugin extends JavaPlugin {
    private ManaManager mana;
    private SkillManager skills;
    private BookManager books;
    private ManaBottle manaBottle;
    private GameManager game;
    private SettingsGUI gui;
    private GameSettingsGUI gameGui;
    private NamespacedKey wandKey;
    private Runnable voiceShutdown = () -> {};

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wandKey = new NamespacedKey(this, "wand");
        mana = new ManaManager(this);
        skills = new SkillManager(this, mana);
        books = new BookManager(this);
        manaBottle = new ManaBottle(this);
        game = new GameManager(this);
        gui = new SettingsGUI(this);
        gameGui = new GameSettingsGUI(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(new WandListener(this), this);
        pm.registerEvents(new LootListener(this), this);
        pm.registerEvents(new GameListener(this, game), this);
        pm.registerEvents(manaBottle, this);
        pm.registerEvents(gui, this);
        pm.registerEvents(gameGui, this);
        getCommand("sihir").setExecutor(new SihirCommand(this));
        mana.start();
        books.startCache();

        if (getConfig().getBoolean("voice.enabled", true)) {
            if (pm.getPlugin("voicechat") != null) {
                try {
                    voiceShutdown = SihirVoice.register(this);
                } catch (Throwable t) {
                    getLogger().warning("Gagal mengaktifkan voice: " + t);
                }
            } else {
                getLogger().warning("Simple Voice Chat tidak ditemukan; aktivasi suara dinonaktifkan.");
            }
        }
    }

    @Override
    public void onDisable() {
        game.shutdown();
        mana.shutdown();
        voiceShutdown.run();
    }

    public ManaManager mana() { return mana; }
    public SkillManager skills() { return skills; }
    public BookManager books() { return books; }
    public ManaBottle manaBottle() { return manaBottle; }
    public GameManager game() { return game; }
    public SettingsGUI gui() { return gui; }
    public GameSettingsGUI gameGui() { return gameGui; }
    public NamespacedKey wandKey() { return wandKey; }
}
