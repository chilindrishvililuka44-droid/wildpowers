package net.wildcraft.wildpowers;

import java.util.List;
import java.util.ArrayList;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

public final class ThunderPower extends Power {
    static final Color Y = Color.fromRGB(255, 230, 30), B = Color.fromRGB(70, 170, 255);

    public ThunderPower() {
        super("thunder", "Thunder", "#FFE61E");
        abilities.add(new LightningDash(this)); abilities.add(new ThunderStrike(this)); abilities.add(new ElectricAura(this)); abilities.add(new ChainLightning(this));
    }

    @Override public Particle ambientParticle() { return Particle.ELECTRIC_SPARK; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35f, 1.8f);
        Fx.p(c, Particle.ELECTRIC_SPARK, 25, 0.5, 0.8, 0.5, 0.4);
        Fx.p(c, Particle.END_ROD, 10, 0.4, 0.6, 0.4, 0.15);
        Fx.dust(c, Y, 1.4f, 12, 0.6); Fx.dust(c, B, 1.4f, 12, 0.6);
        Fx.ring(p.getLocation().add(0, 0.2, 0), 1.2, 16, l -> Fx.p(l, Particle.ELECTRIC_SPARK, 1, 0, 0.1, 0, 0.05));
    }

    static void spark(Location l) {
        Fx.p(l, Particle.ELECTRIC_SPARK, 3, 0.25, 0.3, 0.25, 0.1);
        Fx.dust(l, Y, 1.1f, 2, 0.25); Fx.dust(l, B, 1.1f, 1, 0.25);
    }

    static final class LightningDash extends Ability {
        LightningDash(Power p) { super(p, "lightning_dash", "Lightning Dash"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5f, 1.7f);
            Movement.dash(p, num("speed", 1.9), (int) num("ticks", 6), l -> {
                spark(l);
                if (BlockFx.chance(2)) BlockFx.scorchAt(p, l, Material.BLACKSTONE);
                Fx.arc(l, l.clone().add(Fx.rnd() * 2.4, Fx.rnd() * 2.4, Fx.rnd() * 2.4), q -> Fx.p(q, Particle.ELECTRIC_SPARK, 1, 0, 0, 0, 0));
            });
            return true;
        }
    }

    static final class ThunderStrike extends Ability {
        ThunderStrike(Power p) { super(p, "thunder_strike", "Thunder Strike"); }
        @Override public boolean cast(Player p) {
            double range = num("range", 28);
            Location eye = p.getEyeLocation(); World w = p.getWorld(); Vector dir = eye.getDirection();
            RayTraceResult er = w.rayTraceEntities(eye, dir, range, 0.6, e -> e instanceof LivingEntity le && Combat.targetable(p, le));
            RayTraceResult br = w.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
            Vector hp = null;
            if (er != null && er.getHitPosition() != null) {
                hp = er.getHitPosition();
                if (br != null && br.getHitPosition().distanceSquared(eye.toVector()) < hp.distanceSquared(eye.toVector())) hp = br.getHitPosition();
            } else if (br != null) hp = br.getHitPosition();
            if (hp == null) return fail(p, "No target in sight.");
            final Location t = hp.toLocation(w);
            final double radius = num("radius", 3.5); final int delay = Math.max(2, (int) num("delay", 10));
            Fx.sound(t, Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 2f);
            // Telegraph: converging ring so enemies can dodge
            Fx.task(2, delay, tt -> {
                double r = Math.max(0.4, radius * (1.0 - (double) tt / delay));
                Fx.ring(t.clone().add(0, 0.1, 0), r, 20, l -> { Fx.dust(l, Y, 1.2f, 1, 0); Fx.p(l, Particle.ELECTRIC_SPARK, 1, 0, 0, 0, 0); });
                return true;
            });
            Bukkit.getScheduler().runTaskLater(plugin, () -> strike(p, t, radius), delay);
            return true;
        }

        private void strike(Player p, Location t, double radius) {
            if (!p.isOnline()) return;
            World w = t.getWorld();
            w.strikeLightningEffect(t); // visual only: no damage, no fire
            Location top = t.clone().add(0, 14, 0);
            for (int i = 0; i < 3; i++) Fx.arc(top.clone().add(Fx.rnd(), 0, Fx.rnd()), t, ThunderPower::spark);
            Fx.p(t, Particle.EXPLOSION, 1, 0, 0, 0, 0); BlockFx.crater(p, t, 2.4, 1, Material.BLACKSTONE); Blasts.lightning(p, t, radius);
            Fx.p(t.clone().add(0, 0.5, 0), Particle.ELECTRIC_SPARK, 60, radius / 2, 0.6, radius / 2, 0.5);
            Fx.task(1, 6, k -> { Fx.ring(t.clone().add(0, 0.2, 0), radius * (k + 1) / 6.0, 24, l -> { Fx.dust(l, B, 1.3f, 1, 0); Fx.p(l, Particle.ELECTRIC_SPARK, 1, 0, 0.1, 0, 0.1); }); return true; });
            double dmg = num("damage", 5), kb = num("knockback", 0.6);
            for (LivingEntity e : w.getNearbyLivingEntities(t, radius)) {
                if (e.getLocation().distanceSquared(t) > radius * radius) continue;
                if (Combat.hit(p, e, dmg)) {
                    Combat.push(e, Combat.away(t, e.getLocation(), kb, 0.35));
                    Combat.slow(e, (int) num("slow-ticks", 30), (int) num("slow-amplifier", 1));
                    Fx.arc(t.clone().add(0, 1, 0), e.getLocation().add(0, 1, 0), ThunderPower::spark);
                }
            }
        }
    }

    static final class ElectricAura extends Ability {
        ElectricAura(Power p) { super(p, "electric_aura", "Electric Aura"); }
        @Override public boolean cast(Player p) {
            int dur = (int) num("duration", 100), pulse = Math.max(2, (int) num("pulse-ticks", 20)), sa = (int) num("speed-amplifier", 0);
            double r = num("radius", 4.5), dmg = num("pulse-damage", 1.5);
            if (sa >= 0) p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur, sa, false, false, true)); // secondary bonus only
            Fx.sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 2f);
            Fx.task(2, dur, t -> {
                if (!p.isOnline() || p.isDead()) return false;
                Location c = p.getLocation().add(0, 0.9, 0);
                for (int i = 0; i < 3; i++) {
                    double a = t * 0.5 + i * 2.094;
                    spark(c.clone().add(Math.cos(a) * 1.1, Math.sin(t * 0.3 + i) * 0.7, Math.sin(a) * 1.1));
                }
                if (t % pulse == 0) {
                    LivingEntity best = null; double bd = r * r;
                    for (LivingEntity e : p.getWorld().getNearbyLivingEntities(c, r)) {
                        if (!Combat.targetable(p, e)) continue;
                        double d = e.getLocation().distanceSquared(c);
                        if (d < bd) { bd = d; best = e; }
                    }
                    if (best != null && Combat.hit(p, best, dmg)) {
                        Location tl = best.getLocation().add(0, 1, 0);
                        Fx.arc(c, tl, ThunderPower::spark);
                        Fx.sound(tl, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4f, 2f);
                    }
                }
                return true;
            });
            return true;
        }
    }

    static final class ChainLightning extends Ability {
        ChainLightning(Power p) { super(p, "chain_lightning", "Chain Lightning"); }
        @Override public boolean cast(Player p) {
            double range = num("range", 22);
            Location eye = p.getEyeLocation(); World w = p.getWorld();
            RayTraceResult r = w.rayTraceEntities(eye, eye.getDirection(), range, 0.8, e -> e instanceof LivingEntity le && Combat.targetable(p, le));
            if (r == null || !(r.getHitEntity() instanceof LivingEntity first)) return fail(p, "No target in sight.");
            RayTraceResult br = w.rayTraceBlocks(eye, eye.getDirection(), r.getHitPosition().distance(eye.toVector()), FluidCollisionMode.NEVER, true);
            if (br != null) return fail(p, "Something is blocking the way.");
            int max = (int) num("max-targets", 4); double cr = num("chain-radius", 6), dmg = num("damage", 5), fall = num("falloff", 0.8);
            List<LivingEntity> hit = new ArrayList<>();
            LivingEntity cur = first; Location from = eye.clone().add(0, -0.3, 0); double d = dmg;
            Fx.sound(eye, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.9f);
            while (cur != null && hit.size() < max) {
                Location to = cur.getLocation().add(0, 1, 0);
                Fx.arc(from, to, ThunderPower::spark);
                if (Combat.hit(p, cur, d)) { Fx.p(to, Particle.ELECTRIC_SPARK, 20, 0.3, 0.5, 0.3, 0.3); Fx.sound(to, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6f, 1.8f); }
                hit.add(cur); d *= fall; from = to;
                LivingEntity next = null; double bd = cr * cr;
                for (LivingEntity e : w.getNearbyLivingEntities(to, cr)) {
                    if (hit.contains(e) || !Combat.targetable(p, e)) continue;
                    double dd = e.getLocation().distanceSquared(cur.getLocation());
                    if (dd < bd) { bd = dd; next = e; }
                }
                cur = next;
            }
            return true;
        }
    }
}
