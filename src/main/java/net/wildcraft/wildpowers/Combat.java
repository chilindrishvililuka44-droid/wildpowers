package net.wildcraft.wildpowers;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;
import java.util.*;

/** Central rules for who can be hit and how hard. All balance caps live here. */
public final class Combat {
    private Combat() {}
    private static boolean checking;
    private static final Map<UUID, Long> immune = new HashMap<>();

    /** True while we fire our synthetic protection-check event (our own listeners ignore it). */
    public static boolean checking() { return checking; }
    private static FileConfiguration c() { return WildPowers.get().getConfig(); }

    /** Cheap filter: no friendly fire, no spectators/creative, no pets, no PvP-off worlds. */
    public static boolean targetable(Player src, LivingEntity t) {
        if (t.equals(src) || t.isDead() || !t.isValid() || t instanceof ArmorStand) return false;
        if (t instanceof Player tp) {
            if (tp.getGameMode() == GameMode.SPECTATOR || tp.getGameMode() == GameMode.CREATIVE) return false;
            if (!tp.getWorld().getPVP()) return false;
            if (!c().getBoolean("global.friendly-fire", false)) {
                var main = Bukkit.getScoreboardManager().getMainScoreboard();
                Team a = main.getEntryTeam(src.getName());
                Team b = main.getEntryTeam(tp.getName());
                if (a != null && b != null && a.getName().equals(b.getName())) return false;
            }
        } else {
            if (!c().getBoolean("global.affect-mobs", true)) return false;
            if (t instanceof Tameable tm && tm.isTamed()) return false;
            if (t instanceof Villager || t instanceof WanderingTrader) return false;
        }
        return true;
    }

    /** targetable + region/PvP-plugin veto via a cancellable zero-ish damage event. */
    public static boolean canHarm(Player src, LivingEntity t) {
        if (!targetable(src, t)) { debug(src, "not targetable: " + t.getType()); return false; }
        if (!c().getBoolean("global.respect-protection", true)) return true;
        EntityDamageByEntityEvent ev;
        try {
            DamageSource ds = magic(src);
            ev = new EntityDamageByEntityEvent(src, t, EntityDamageEvent.DamageCause.MAGIC, ds, 0.001);
            checking = true;
            try { Bukkit.getPluginManager().callEvent(ev); } finally { checking = false; }
        } catch (Throwable ex) {
            WildPowers.get().getLogger().warning("Protection check failed, allowing the hit: " + ex);
            debug(src, "protection check error: " + ex);
            return true;
        }
        if (ev.isCancelled()) debug(src, "vetoed by a protection/PvP plugin (region?) on " + t.getType());
        return !ev.isCancelled();
    }

    /** Magic damage caused by the player. Paper requires a direct entity whenever a causing entity is set. */
    private static DamageSource magic(Player src) {
        return DamageSource.builder(DamageType.INDIRECT_MAGIC).withCausingEntity(src).withDirectEntity(src).build();
    }

    public static void debug(Player p, String msg) {
        if (c().getBoolean("global.debug", false)) { p.sendActionBar(net.kyori.adventure.text.Component.text("[WP debug] " + msg)); WildPowers.get().getLogger().info("[debug] " + p.getName() + ": " + msg); }
    }

    public static boolean hit(Player src, LivingEntity t, double dmg) {
        if (!canHarm(src, t)) return false;
        PowerManager pmg = WildPowers.get().powers();
        double d = Math.min(dmg * pmg.levels().damageMultiplier(src), c().getDouble("global.max-ability-damage", 9.0));
        if (d > 0) {
            // Indirect damage (causing entity = caster, no direct attacker entity): kill credit is kept, but no
            // player-vs-entity melee event is fired, so anticheats don't see a long-range "reach" hit.
            boolean mob = !(t instanceof Player);
            double before = t.getHealth();
            try {
                if (mob) { t.setNoDamageTicks(0); t.setKiller(src); }
                t.damage(d, magic(src));
            } catch (Throwable ex) {
                WildPowers.get().getLogger().warning("Damage with source failed (" + ex + "), using plain damage.");
                debug(src, "damage source error: " + ex);
                t.damage(d);
            }
            if (mob && !t.isDead() && t.getHealth() >= before - 0.0001) { t.damage(d); debug(src, "damage ignored, used plain damage on " + t.getType()); }
            ShadowPower.breakCloak(src);
        }
        Power pw = pmg.getPower(src);
        if (pw != null) {
            Location l = t.getLocation().add(0, 1, 0);
            Fx.dust(l, pw.color(), 1.4f, 10, 0.4); Fx.p(l, Particle.CRIT, 8, 0.3, 0.4, 0.3, 0.3);
        }
        pmg.levels().hitXp(src, t);
        return true;
    }

    /** Sets (never adds) velocity, clamped so knockback can't stack or become extreme. */
    public static void push(LivingEntity t, Vector v) {
        Vector r = v.clone();
        double maxY = c().getDouble("global.max-vertical-knockback", 0.9), max = c().getDouble("global.max-knockback", 1.6);
        if (r.getY() > maxY) r.setY(maxY);
        if (r.length() > max) r.normalize().multiply(max);
        t.setVelocity(r);
    }

    public static Vector away(Location from, Location to, double horizontal, double lift) {
        Vector d = to.toVector().subtract(from.toVector()).setY(0);
        if (d.lengthSquared() < 1e-4) d = new Vector(Math.random() - 0.5, 0, Math.random() - 0.5);
        if (d.lengthSquared() < 1e-6) d = new Vector(1, 0, 0);
        return d.normalize().multiply(horizontal).setY(lift);
    }

    /** Capped slow with immunity afterwards, so nothing can be chain-slowed forever. */
    public static boolean slow(LivingEntity t, int ticks, int amp) {
        long now = System.currentTimeMillis();
        Long u = immune.get(t.getUniqueId());
        if (u != null && u > now) return false;
        if (immune.size() > 500) immune.values().removeIf(v -> v < now);
        int d = Math.min(ticks, c().getInt("global.max-cc-ticks", 60));
        int a = Math.min(amp, c().getInt("global.max-slow-amplifier", 3));
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, d, a, false, true, true));
        immune.put(t.getUniqueId(), now + d * 50L + c().getInt("global.cc-immunity-ticks", 40) * 50L);
        return true;
    }
}
