package com.sihir;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class GameListener implements Listener {
    private final SihirPlugin plugin;
    private final GameManager game;

    public GameListener(SihirPlugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        if (game.handleDeath(p)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline() && p.isDead()) p.spigot().respawn();
            }, 2L);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Location l = game.spectatorSpawn(p);
        if (l == null) return;
        e.setRespawnLocation(l);
        Bukkit.getScheduler().runTaskLater(plugin, () -> p.setGameMode(GameMode.SPECTATOR), 2L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { game.handleQuit(e.getPlayer()); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { game.handleJoin(e.getPlayer()); }

    /** Pemain tidak bisa bergerak (x/z) saat hitung mundur. */
    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        if (game.state() != GameManager.State.COUNTDOWN || !game.isPlaying(e.getPlayer())) return;
        Location f = e.getFrom(), t = e.getTo();
        if (t == null) return;
        if (f.getX() != t.getX() || f.getZ() != t.getZ()) {
            Location n = f.clone();
            n.setYaw(t.getYaw());
            n.setPitch(t.getPitch());
            e.setTo(n);
        }
    }

    /** Tidak ada damage saat persiapan, hitung mundur, dan setelah ada pemenang. */
    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !game.isPlaying(p)) return;
        GameManager.State s = game.state();
        if (s == GameManager.State.PREPARING || s == GameManager.State.COUNTDOWN || s == GameManager.State.ENDING) {
            e.setCancelled(true);
        }
    }

    /** Tidak ada PvP selama masa grace. */
    @EventHandler
    public void onPvp(EntityDamageByEntityEvent e) {
        if (!game.graceActive()) return;
        if (!(e.getEntity() instanceof Player v) || !game.isPlaying(v)) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
        if (d instanceof Player) e.setCancelled(true);
    }
}
