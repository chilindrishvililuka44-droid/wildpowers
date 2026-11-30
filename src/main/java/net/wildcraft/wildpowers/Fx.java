package net.wildcraft.wildpowers;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.*;

/** Particle / sound / scheduling helpers. Every task started here stops itself. */
public final class Fx {
    private Fx() {}
    public static double density() { return WildPowers.get().getConfig().getDouble("global.particle-density", 1.0); }
    public static int n(int c) { return Math.max(1, (int) Math.round(c * density())); }
    public static double rnd() { return ThreadLocalRandom.current().nextDouble() - 0.5; }

    public static void p(Location l, Particle pt, int count, double dx, double dy, double dz, double speed) {
        l.getWorld().spawnParticle(pt, l, n(count), dx, dy, dz, speed);
    }
    public static void dust(Location l, Color c, float size, int count, double spread) {
        l.getWorld().spawnParticle(Particle.DUST, l, n(count), spread, spread, spread, 0, new Particle.DustOptions(c, size));
    }
    public static void block(Location l, Material m, int count, double spread) {
        l.getWorld().spawnParticle(Particle.BLOCK, l, n(count), spread, spread * 0.5, spread, 0.0, m.createBlockData());
    }
    public static void sound(Location l, Sound s, float vol, float pitch) { l.getWorld().playSound(l, s, vol, pitch); }

    public static void ring(Location c, double r, int points, Consumer<Location> f) {
        int pts = Math.max(8, (int) (points * density()));
        for (int i = 0; i < pts; i++) {
            double a = 2 * Math.PI * i / pts;
            f.accept(c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r));
        }
    }
    public static void line(Location a, Location b, double step, Consumer<Location> f) {
        Vector v = b.toVector().subtract(a.toVector()); double len = v.length();
        if (len < 1e-4) { f.accept(a.clone()); return; }
        v.normalize().multiply(step);
        Location cur = a.clone();
        for (double d = 0; d <= len; d += step) { f.accept(cur.clone()); cur.add(v); }
    }
    /** Jagged electric-style line. */
    public static void arc(Location a, Location b, Consumer<Location> f) {
        Vector v = b.toVector().subtract(a.toVector()); double len = v.length();
        if (len < 0.1) return;
        int segs = Math.max(2, (int) (len / 0.6)); Vector dir = v.clone().normalize();
        Location prev = a.clone();
        for (int i = 1; i <= segs; i++) {
            Location pt = a.clone().add(dir.clone().multiply(len * i / segs));
            if (i < segs) pt.add(rnd() * 0.7, rnd() * 0.7, rnd() * 0.7);
            line(prev, pt, 0.3, f); prev = pt;
        }
    }

    /** Runs step every `period` ticks until it returns false or `duration` ticks pass. Exceptions end the task. */
    public static void task(int period, int duration, IntPredicate step) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                boolean go;
                try { go = step.test(t); }
                catch (Throwable ex) { WildPowers.get().getLogger().warning("Effect task error: " + ex); go = false; }
                t += period;
                if (!go || t >= duration) cancel();
            }
        }.runTaskTimer(WildPowers.get(), 0L, period);
    }

    /** Area that applies `effect` to hittable entities every `pulse` ticks (after `arm` ticks) for `duration` ticks. */
    public static void zone(Player owner, Supplier<Location> center, double r, int duration, int pulse, int arm,
                            BiConsumer<Location, Integer> fx, BiConsumer<Location, LivingEntity> effect) {
        task(2, duration, t -> {
            if (!owner.isOnline()) return false;
            Location c = center.get(); if (c == null) return false;
            fx.accept(c, t);
            if (t >= arm && t % pulse == 0) {
                for (LivingEntity e : c.getWorld().getNearbyLivingEntities(c, r)) {
                    if (e.getLocation().distanceSquared(c) > r * r) continue;
                    if (Combat.canHarm(owner, e)) effect.accept(c, e);
                }
            }
            return true;
        });
    }

    /** Rotating rune circle (double ring + pentagram) on the ground. */
    public static void sigil(Location c0, Color a, Color b, int ticks) {
        final Location c = c0.clone();
        task(2, ticks, t -> {
            double rot = t * 0.18;
            ring(c, 1.7, 22, l -> dust(l, a, 1.1f, 1, 0));
            ring(c, 1.1, 14, l -> dust(l, b, 0.9f, 1, 0));
            Location[] pts = new Location[5];
            for (int i = 0; i < 5; i++) {
                double ang = rot + i * 2 * Math.PI / 5;
                pts[i] = c.clone().add(Math.cos(ang) * 1.5, 0.05, Math.sin(ang) * 1.5);
            }
            for (int i = 0; i < 5; i++) line(pts[i], pts[(i + 2) % 5], 0.4, l -> dust(l, b, 1.0f, 1, 0));
            return true;
        });
    }

    /** Two strands spiralling up around the player. */
    public static void helix(Player p, Color a, Color b, int ticks) {
        task(1, ticks, t -> {
            if (!p.isOnline()) return false;
            double y = t * 2.2 / ticks, ang = t * 0.7;
            Location base = p.getLocation();
            for (int s = 0; s < 2; s++) {
                double an = ang + s * Math.PI;
                Location l = base.clone().add(Math.cos(an) * 0.9, 0.1 + y, Math.sin(an) * 0.9);
                dust(l, s == 0 ? a : b, 1.2f, 2, 0.03); p(l, Particle.END_ROD, 1, 0, 0, 0, 0.01);
            }
            return true;
        });
    }

    public static void levelUp(Player p) {
        Location c = p.getLocation();
        sound(c, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f); sound(c, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        helix(p, Color.fromRGB(255, 215, 0), Color.WHITE, 24);
        p(c.clone().add(0, 1, 0), Particle.FIREWORK, 40, 0.6, 0.9, 0.6, 0.15);
        task(1, 8, t -> { ring(p.getLocation().add(0, 0.1, 0), 0.5 + t * 0.4, 20, l -> dust(l, Color.fromRGB(255, 215, 0), 1.3f, 1, 0)); return true; });
    }

    public static void modeEnter(Player p, Color col) {
        sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.4f);
        helix(p, col, Color.WHITE, 14);
        sigil(p.getLocation().add(0, 0.1, 0), col, Color.WHITE, 12);
    }
}
