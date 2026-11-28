package com.sihir;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

public final class Skills {
    private Skills() {}

    // ───────────── Wind Dash ─────────────
    public static final class WindDash extends Skill {
        public WindDash(SihirPlugin pl) { super(pl, "wind_dash", "Wind Dash", Material.FEATHER); }

        @Override
        public boolean cast(Player p, double power) {
            Vector d = p.getLocation().getDirection();
            d.setY(Math.max(d.getY() * 0.5, 0.12)).normalize().multiply(power);
            p.setVelocity(d);
            plugin.skills().grantNoFall(p, 40);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1.2f);
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (!p.isOnline() || t++ > 8) { cancel(); return; }
                    p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 8, 0.25, 0.4, 0.25, 0.02);
                }
            }.runTaskTimer(plugin, 0L, 1L);
            return true;
        }
    }

    // ───────────── Wind Jump ─────────────
    public static final class WindJump extends Skill {
        public WindJump(SihirPlugin pl) { super(pl, "wind_jump", "Wind Jump", Material.WIND_CHARGE); }

        @Override
        public boolean cast(Player p, double power) {
            Vector v = p.getVelocity();
            v.setX(v.getX() * 0.5).setZ(v.getZ() * 0.5).setY(power);
            p.setVelocity(v);
            plugin.skills().grantNoFall(p, 120);
            World w = p.getWorld();
            w.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 1f);
            w.spawnParticle(Particle.CLOUD, p.getLocation(), 40, 0.5, 0.1, 0.5, 0.08);
            return true;
        }
    }

    // ───────────── Stun Slam ─────────────
    public static final class StunSlam extends Skill {
        public StunSlam(SihirPlugin pl) { super(pl, "stun_slam", "Stun Slam", Material.MACE); }

        @Override
        public boolean cast(Player p, double power) {
            if (p.isOnGround()) {
                p.sendActionBar(Component.text("Stun Slam harus dipakai di udara!", NamedTextColor.RED));
                return false;
            }
            plugin.skills().grantNoFall(p, 200);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1f, 0.6f);
            new BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    t++;
                    if (!p.isOnline() || p.isDead() || t > 100) { cancel(); return; }
                    if (t > 1 && p.isOnGround()) { land(p, power); cancel(); return; }
                    p.setVelocity(new Vector(0, -2.5, 0));
                    p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 5, 0.2, 0.5, 0.2, 0.01);
                }
            }.runTaskTimer(plugin, 0L, 1L);
            return true;
        }

        private void land(Player p, double radius) {
            Location loc = p.getLocation();
            World w = loc.getWorld();
            double dmg = radius * 1.5;
            for (LivingEntity e : loc.getNearbyLivingEntities(radius)) {
                if (e.equals(p)) continue;
                e.damage(dmg, p);
                e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 6));
                e.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 50, 200)); // tidak bisa lompat
                Vector away = e.getLocation().toVector().subtract(loc.toVector()).setY(0);
                if (away.lengthSquared() > 0) away.normalize().multiply(0.4);
                away.setY(0.5);
                e.setVelocity(away);
            }
            w.playSound(loc, Sound.ENTITY_MACE_SMASH_GROUND_HEAVY, 1.5f, 0.8f);
            w.spawnParticle(Particle.EXPLOSION, loc, 1);
            crack(loc, radius);
        }

        private void crack(Location center, double radius) {
            World w = center.getWorld();
            int r = (int) Math.ceil(radius);
            int cx = center.getBlockX(), cy = center.getBlockY(), cz = center.getBlockZ();
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist > radius) continue;
                    if (rnd.nextDouble() > 0.65) continue; // retakan acak
                    Block b = null;
                    for (int y = cy + 1; y >= cy - 3; y--) {
                        Block c = w.getBlockAt(cx + dx, y, cz + dz);
                        if (c.getType().isSolid() && c.getRelative(BlockFace.UP).isPassable()) { b = c; break; }
                    }
                    if (b == null) continue;
                    BlockData data = b.getBlockData();
                    float h = (float) ((1.0 - dist / radius) * 0.6 + 0.25 + rnd.nextDouble() * 0.2);
                    Location at = b.getLocation();
                    long delay = (long) (dist * 1.2); // gelombang menyebar keluar
                    Bukkit.getScheduler().runTaskLater(plugin, () -> lift(at, data, h), delay);
                }
            }
        }

        private Transformation tr(float h) {
            return new Transformation(new Vector3f(-0.001f, h - 0.001f, -0.001f), new AxisAngle4f(),
                    new Vector3f(1.002f, 1.002f, 1.002f), new AxisAngle4f());
        }

        private void lift(Location at, BlockData data, float h) {
            World w = at.getWorld();
            BlockDisplay d = w.spawn(at, BlockDisplay.class, e -> {
                e.setBlock(data);
                e.setPersistent(false);
                e.setInterpolationDuration(3);
            });
            w.spawnParticle(Particle.BLOCK, at.clone().add(0.5, 1.1, 0.5), 8, 0.3, 0.1, 0.3, data);
            Bukkit.getScheduler().runTaskLater(plugin, () -> { d.setInterpolationDelay(0); d.setTransformation(tr(h)); }, 1L);
            Bukkit.getScheduler().runTaskLater(plugin, () -> { d.setInterpolationDelay(0); d.setTransformation(tr(0f)); }, 14L);
            Bukkit.getScheduler().runTaskLater(plugin, d::remove, 19L);
        }
    }

    // ───────────── Blink ─────────────
    public static final class Blink extends Skill {
        public Blink(SihirPlugin pl) { super(pl, "blink", "Blink", Material.ENDER_PEARL); }

        @Override
        public boolean cast(Player p, double power) {
            Location eye = p.getEyeLocation();
            Vector dir = eye.getDirection().normalize();
            World w = p.getWorld();
            RayTraceResult r = w.rayTraceBlocks(eye, dir, power, FluidCollisionMode.NEVER, true);
            Location dest = (r != null)
                    ? r.getHitPosition().toLocation(w).subtract(dir.clone().multiply(0.6))
                    : eye.clone().add(dir.clone().multiply(power));
            dest.setY(dest.getY() - p.getEyeHeight());
            if (!dest.getBlock().isPassable()) dest.add(0, 1, 0);
            dest.setYaw(eye.getYaw());
            dest.setPitch(eye.getPitch());
            w.spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.5);
            p.teleport(dest);
            w.spawnParticle(Particle.PORTAL, dest.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.5);
            w.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);
            plugin.skills().grantNoFall(p, 40);
            return true;
        }
    }

    // ───────────── Gale Burst ─────────────
    public static final class GaleBurst extends Skill {
        public GaleBurst(SihirPlugin pl) { super(pl, "gale_burst", "Gale Burst", Material.BREEZE_ROD); }

        @Override
        public boolean cast(Player p, double power) {
            Location loc = p.getLocation();
            for (LivingEntity e : loc.getNearbyLivingEntities(5)) {
                if (e.equals(p)) continue;
                Vector away = e.getLocation().toVector().subtract(loc.toVector()).setY(0);
                if (away.lengthSquared() > 0) away.normalize();
                e.setVelocity(away.multiply(power).setY(0.4));
            }
            World w = p.getWorld();
            w.spawnParticle(Particle.CLOUD, loc.clone().add(0, 0.5, 0), 80, 1.5, 0.2, 1.5, 0.15);
            w.playSound(loc, Sound.ENTITY_BREEZE_WIND_BURST, 1.2f, 0.8f);
            return true;
        }
    }
}
