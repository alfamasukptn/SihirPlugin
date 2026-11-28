package com.sihir;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Mengatur satu putaran minigame: RTP, chest, border menyempit, eliminasi, pemenang. */
public class GameManager {
    public enum State { IDLE, PREPARING, COUNTDOWN, RUNNING, ENDING }
    private enum Stage { WAIT, SHRINK, FINAL }

    private final SihirPlugin plugin;
    private final GameLoot loot;
    private final Random rnd = new Random();

    private State state = State.IDLE;
    private World world;
    private double cx, cz;
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final Set<UUID> eliminated = new HashSet<>();
    private final Map<UUID, Location> deathLocs = new HashMap<>();
    private final List<Location> chests = new ArrayList<>();
    private BukkitTask tickTask, countdownTask, endTask;
    private BossBar bar;

    // border asli, dikembalikan saat game selesai
    private Location oldCenter;
    private double oldSize, oldDamage, oldBuffer;
    private int oldWarn;

    // jadwal border
    private Stage stage = Stage.FINAL;
    private int remaining, totalStage, phase, phases, waitSec, shrinkSec, graceLeft;
    private double startSize, finalSize;

    public GameManager(SihirPlugin plugin) {
        this.plugin = plugin;
        this.loot = new GameLoot(plugin);
    }

    public State state() { return state; }
    public boolean isPlaying(Player p) { return alive.contains(p.getUniqueId()); }
    public boolean graceActive() { return state == State.RUNNING && graceLeft > 0; }

    // ───────────── start ─────────────
    public void start(CommandSender sender) {
        if (state != State.IDLE) { sender.sendMessage(Component.text("Game sedang berjalan.", NamedTextColor.RED)); return; }
        FileConfiguration cfg = plugin.getConfig();

        World w;
        double x, z;
        String cw = cfg.getString("game.center.world", "");
        if (cw != null && !cw.isEmpty() && Bukkit.getWorld(cw) != null) {
            w = Bukkit.getWorld(cw);
            x = cfg.getDouble("game.center.x");
            z = cfg.getDouble("game.center.z");
        } else {
            w = sender instanceof Player sp ? sp.getWorld() : Bukkit.getWorlds().get(0);
            Location s = w.getSpawnLocation();
            x = s.getX();
            z = s.getZ();
        }
        if (w.getEnvironment() != World.Environment.NORMAL) {
            sender.sendMessage(Component.text("Game hanya bisa di dunia overworld.", NamedTextColor.RED));
            return;
        }
        List<Player> players = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getGameMode() != GameMode.SPECTATOR) players.add(p);
        int min = cfg.getInt("game.min-players", 2);
        if (players.size() < min) {
            sender.sendMessage(Component.text("Pemain kurang (butuh " + min + ", ada " + players.size()
                    + "). Pemain yang sedang spectator tidak ikut.", NamedTextColor.RED));
            return;
        }

        world = w; cx = x; cz = z;
        startSize = Math.max(50, cfg.getDouble("game.border.start-size", 500));
        finalSize = Math.max(5, Math.min(cfg.getDouble("game.border.final-size", 40), startSize - 10));
        phases = Math.max(1, cfg.getInt("game.border.phases", 5));
        waitSec = Math.max(1, cfg.getInt("game.border.wait-seconds", 90));
        shrinkSec = Math.max(1, cfg.getInt("game.border.shrink-seconds", 60));

        WorldBorder b = world.getWorldBorder();
        oldCenter = b.getCenter(); oldSize = b.getSize(); oldDamage = b.getDamageAmount();
        oldBuffer = b.getDamageBuffer(); oldWarn = b.getWarningDistance();
        b.setCenter(cx, cz);
        b.setSize(startSize);
        b.setDamageAmount(cfg.getDouble("game.border.damage", 2.0));
        b.setDamageBuffer(0);
        b.setWarningDistance(10);

        alive.clear(); eliminated.clear(); deathLocs.clear(); chests.clear();
        for (Player p : players) alive.add(p.getUniqueId());
        state = State.PREPARING;
        broadcast("Menyiapkan arena " + (int) startSize + "x" + (int) startSize + "...", NamedTextColor.YELLOW);

        int half = (int) (startSize / 2) - 8;
        int chestCount = Math.max(0, cfg.getInt("game.chest-count", 60));
        AtomicInteger pending = new AtomicInteger(players.size() + chestCount);
        Runnable done = () -> {
            if (pending.decrementAndGet() == 0) Bukkit.getScheduler().runTask(plugin, this::beginCountdown);
        };
        double spacing = Math.max(10, startSize / Math.ceil(Math.sqrt(players.size())) * 0.5);
        List<Location> spawns = new ArrayList<>();

        for (int i = 0; i < chestCount; i++) placeChest(half, done);
        for (Player p : players) {
            findSafe(half, 12,
                    loc -> spawns.stream().allMatch(o -> o.distance(loc) >= spacing),
                    loc -> {
                        spawns.add(loc);
                        p.teleportAsync(loc).thenRun(() -> { prepare(p); done.run(); });
                    },
                    () -> p.teleportAsync(center()).thenRun(() -> { prepare(p); done.run(); }));
        }
    }

    // ───────────── RTP & chest ─────────────
    private void findSafe(int half, int attempts, Predicate<Location> accept, Consumer<Location> ok, Runnable fail) {
        if (attempts <= 0) { fail.run(); return; }
        int x = (int) cx + rnd.nextInt(half * 2 + 1) - half;
        int z = (int) cz + rnd.nextInt(half * 2 + 1) - half;
        world.getChunkAtAsync(x >> 4, z >> 4).thenAccept(ch -> {
            Block top = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Material t = top.getType();
            boolean bad = top.isLiquid() || t == Material.LAVA || t == Material.WATER
                    || t == Material.POWDER_SNOW || top.getY() <= world.getMinHeight();
            Location loc = top.getLocation().add(0.5, 1, 0.5);
            boolean spacingOk = attempts <= 3 || accept.test(loc);
            if (bad || !spacingOk) findSafe(half, attempts - 1, accept, ok, fail);
            else ok.accept(loc);
        });
    }

    private void placeChest(int half, Runnable done) {
        findSafe(half, 10, l -> true, loc -> {
            Block b = loc.getBlock();
            if (b.getType().isAir() || b.isReplaceable()) {
                org.bukkit.block.data.type.Chest data =
                        (org.bukkit.block.data.type.Chest) Material.CHEST.createBlockData();
                BlockFace[] faces = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
                data.setFacing(faces[rnd.nextInt(4)]);
                b.setBlockData(data);
                if (b.getState() instanceof Chest c) {
                    loot.fill(c.getBlockInventory());
                    chests.add(b.getLocation());
                }
            }
            done.run();
        }, done);
    }

    private void prepare(Player p) {
        p.getInventory().clear();
        p.setGameMode(GameMode.SURVIVAL);
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(attr != null ? attr.getValue() : 20.0);
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        p.setLevel(0);
        p.setExp(0f);
        for (PotionEffect ef : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(ef.getType());
        plugin.mana().fill(p);
    }

    public Location center() {
        return new Location(world, cx, world.getHighestBlockYAt((int) cx, (int) cz) + 10, cz);
    }

    // ───────────── hitung mundur & mulai ─────────────
    private void beginCountdown() {
        if (state != State.PREPARING) return;
        state = State.COUNTDOWN;
        broadcast(chests.size() + " chest tersebar di arena. Bersiaplah!", NamedTextColor.GREEN);
        int[] t = {Math.max(1, plugin.getConfig().getInt("game.countdown", 10))};
        countdownTask = new BukkitRunnable() {
            @Override public void run() {
                if (t[0] <= 0) { cancel(); go(); return; }
                titleAlive(String.valueOf(t[0]), "Bersiaplah...", NamedTextColor.GOLD);
                t[0]--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void go() {
        state = State.RUNNING;
        graceLeft = Math.max(0, plugin.getConfig().getInt("game.grace-seconds", 60));
        stage = Stage.WAIT;
        remaining = totalStage = waitSec;
        phase = 0;
        titleAlive("MULAI!", "Cari chest, kumpulkan buku sihir!", NamedTextColor.GREEN);
        if (graceLeft > 0) broadcast("PvP aktif dalam " + graceLeft + " detik.", NamedTextColor.YELLOW);

        bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        for (Player p : Bukkit.getOnlinePlayers()) p.showBossBar(bar);
        updateBar();
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    private double nextTarget() {
        return startSize - (startSize - finalSize) * (phase + 1) / phases;
    }

    private void tick() {
        if (state != State.RUNNING) return;
        if (graceLeft > 0 && --graceLeft == 0) broadcast("PvP sekarang aktif!", NamedTextColor.RED);

        switch (stage) {
            case WAIT -> {
                remaining--;
                if (remaining == 60 || remaining == 30 || (remaining <= 10 && remaining > 0 && (remaining <= 5 || remaining == 10))) {
                    broadcast("Border menyempit dalam " + remaining + " detik!", NamedTextColor.GOLD);
                }
                if (remaining <= 0) startShrink();
            }
            case SHRINK -> {
                remaining--;
                if (remaining <= 0) {
                    phase++;
                    if (phase >= phases) {
                        stage = Stage.FINAL;
                        broadcast("Border final! Bertarunglah sampai akhir.", NamedTextColor.RED);
                    } else {
                        stage = Stage.WAIT;
                        remaining = totalStage = waitSec;
                    }
                }
            }
            case FINAL -> { }
        }
        updateBar();
    }

    private void startShrink() {
        double target = nextTarget();
        world.getWorldBorder().setSize(target, shrinkSec);
        stage = Stage.SHRINK;
        remaining = totalStage = shrinkSec;
        broadcast("Border menyempit ke " + (int) target + "x" + (int) target + "!", NamedTextColor.RED);
        int extra = plugin.getConfig().getInt("game.extra-chests-per-phase", 10);
        if (extra > 0) {
            int half = Math.max(5, (int) (target / 2) - 3);
            for (int i = 0; i < extra; i++) placeChest(half, () -> { });
            broadcast(extra + " chest baru muncul di dalam border!", NamedTextColor.GREEN);
        }
    }

    private void updateBar() {
        if (bar == null) return;
        String txt = switch (stage) {
            case WAIT -> "Border -> " + (int) nextTarget() + " dalam " + remaining + "s";
            case SHRINK -> "Border menyempit! " + remaining + "s";
            case FINAL -> "Border final";
        };
        if (graceLeft > 0) txt = "PvP aktif dalam " + graceLeft + "s  |  " + txt;
        txt += "  |  Hidup: " + alive.size();
        bar.name(Component.text(txt, NamedTextColor.RED));
        bar.progress(stage == Stage.FINAL ? 1f : Math.max(0f, Math.min(1f, remaining / (float) Math.max(1, totalStage))));
    }

    // ───────────── eliminasi & pemenang ─────────────
    /** @return true jika kematian ini ditangani game (pemain hidup di game yang berjalan). */
    public boolean handleDeath(Player p) {
        if (state != State.RUNNING || !alive.remove(p.getUniqueId())) return false;
        eliminated.add(p.getUniqueId());
        deathLocs.put(p.getUniqueId(), p.getLocation());
        broadcast(p.getName() + " tereliminasi! Sisa " + alive.size() + " pemain.", NamedTextColor.RED);
        checkWin();
        return true;
    }

    public Location spectatorSpawn(Player p) {
        if (state == State.IDLE || !eliminated.contains(p.getUniqueId())) return null;
        return deathLocs.getOrDefault(p.getUniqueId(), center());
    }

    public void handleQuit(Player p) {
        if (state == State.IDLE || state == State.ENDING) return;
        if (!alive.remove(p.getUniqueId())) return;
        eliminated.add(p.getUniqueId());
        Location l = p.getLocation();
        for (ItemStack it : p.getInventory().getContents()) {
            if (it != null) l.getWorld().dropItemNaturally(l, it);
        }
        p.getInventory().clear();
        broadcast(p.getName() + " keluar dari game. Sisa " + alive.size() + " pemain.", NamedTextColor.RED);
        checkWin();
    }

    public void handleJoin(Player p) {
        if (state == State.IDLE) return;
        if (alive.contains(p.getUniqueId())) { showBar(p); return; }
        eliminated.add(p.getUniqueId());
        p.setGameMode(GameMode.SPECTATOR);
        p.teleportAsync(center());
        showBar(p);
    }

    public void showBar(Player p) { if (bar != null) p.showBossBar(bar); }

    private void checkWin() {
        if (state != State.RUNNING || alive.size() > 1) return;
        end(alive.isEmpty() ? null : alive.iterator().next());
    }

    private void end(UUID winner) {
        state = State.ENDING;
        if (tickTask != null) tickTask.cancel();
        Player w = winner == null ? null : Bukkit.getPlayer(winner);
        if (w != null) {
            broadcast(w.getName() + " memenangkan game!", NamedTextColor.GOLD);
            w.showTitle(Title.title(Component.text("MENANG!", NamedTextColor.GOLD),
                    Component.text("Kamu pemain terakhir yang bertahan"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(4), Duration.ofMillis(500))));
            for (int i = 0; i < 3; i++) {
                Location l = w.getLocation().add(rnd.nextInt(5) - 2, 1, rnd.nextInt(5) - 2);
                w.getWorld().spawn(l, Firework.class, fw -> {
                    FireworkMeta m = fw.getFireworkMeta();
                    m.addEffect(FireworkEffect.builder().withColor(Color.AQUA, Color.PURPLE)
                            .with(FireworkEffect.Type.BALL_LARGE).build());
                    m.setPower(1);
                    fw.setFireworkMeta(m);
                });
            }
        } else {
            broadcast("Game berakhir seri.", NamedTextColor.YELLOW);
        }
        endTask = Bukkit.getScheduler().runTaskLater(plugin, this::finish, 200L);
    }

    public void stop(CommandSender sender) {
        if (state == State.IDLE) { sender.sendMessage(Component.text("Tidak ada game yang berjalan.", NamedTextColor.RED)); return; }
        broadcast("Game dihentikan oleh admin.", NamedTextColor.YELLOW);
        finish();
    }

    private void finish() {
        if (state == State.IDLE) return;
        if (tickTask != null) tickTask.cancel();
        if (countdownTask != null) countdownTask.cancel();
        if (endTask != null) endTask.cancel();

        if (world != null) {
            WorldBorder b = world.getWorldBorder();
            b.setCenter(oldCenter);
            b.setSize(oldSize);
            b.setDamageAmount(oldDamage);
            b.setDamageBuffer(oldBuffer);
            b.setWarningDistance(oldWarn);
            for (Location l : chests) {
                Block bl = l.getBlock();
                if (bl.getType() == Material.CHEST) bl.setType(Material.AIR, false);
            }
        }
        chests.clear();

        if (bar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
            bar = null;
        }
        Set<UUID> all = new HashSet<>(alive);
        all.addAll(eliminated);
        for (UUID id : all) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.setGameMode(GameMode.SURVIVAL);
            p.getInventory().clear();
            var attr = p.getAttribute(Attribute.MAX_HEALTH);
            p.setHealth(attr != null ? attr.getValue() : 20.0);
            p.setFoodLevel(20);
            for (PotionEffect ef : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(ef.getType());
            if (world != null) p.teleportAsync(world.getSpawnLocation());
        }
        alive.clear(); eliminated.clear(); deathLocs.clear();
        state = State.IDLE;
    }

    public void shutdown() {
        if (state != State.IDLE) finish();
    }

    // ───────────── util ─────────────
    private void broadcast(String text, NamedTextColor c) {
        Bukkit.broadcast(Component.text("[Sihir] ", NamedTextColor.LIGHT_PURPLE).append(Component.text(text, c)));
    }

    private void titleAlive(String main, String sub, NamedTextColor c) {
        Title t = Title.title(Component.text(main, c), Component.text(sub),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(900), Duration.ofMillis(100)));
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.showTitle(t);
        }
    }
}
