package net.wildcraft.wildpowers;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Note: abilities only particle-ignite entities; no fire blocks are ever placed. */
public final class FirePower extends Power {
    static final Color ORANGE = Color.fromRGB(255, 120, 0), RED = Color.fromRGB(220, 30, 0);

    public FirePower() {
        super("fire", "Fire", "#FF5A1F");
        abilities.add(new Fireball(this)); abilities.add(new FlameDash(this)); abilities.add(new InfernoRing(this)); abilities.add(new MeteorStrike(this));
    }

    @Override public Particle ambientParticle() { return Particle.FLAME; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ITEM_FIRECHARGE_USE, 1f, 0.8f);
        Fx.p(c, Particle.FLAME, 25, 0.4, 0.7, 0.4, 0.06); Fx.p(c, Particle.LAVA, 8, 0.4, 0.6, 0.4, 0);
        Fx.dust(c, ORANGE, 1.5f, 10, 0.5); Fx.dust(c, RED, 1.5f, 10, 0.5);
        Fx.ring(p.getLocation().add(0, 0.2, 0), 1.2, 16, l -> Fx.p(l, Particle.SMALL_FLAME, 1, 0, 0.1, 0, 0.02));
    }

    static void flame(Location l) {
        Fx.p(l, Particle.FLAME, 3, 0.15, 0.15, 0.15, 0.02); Fx.dust(l, ORANGE, 1.2f, 2, 0.15); Fx.dust(l, RED, 1f, 1, 0.15);
        if (Math.random() < 0.25) Fx.p(l, Particle.LAVA, 1, 0.1, 0.1, 0.1, 0);
    }

    static void ignite(LivingEntity e, int ticks) { e.setFireTicks(Math.max(e.getFireTicks(), ticks)); }

    static final class Fireball extends Ability {
        Fireball(Power p) { super(p, "fireball", "Fireball"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 0.8f);
            double radius = num("radius", 3), dmg = num("damage", 5), kb = num("knockback", 0.8); int ft = (int) num("fire-ticks", 60);
            Bolt.launch(p, p.getEyeLocation().getDirection(), num("speed", 1.1), num("range", 40), 0.9,
                    l -> { flame(l); Fx.p(l, Particle.LARGE_SMOKE, 1, .15, .15, .15, .01); Fx.p(l, Particle.LAVA, 1, .2, .2, .2, 0); Blasts.pillar(l, 0, Particle.SMALL_FLAME); },
                    (loc, hit) -> {
                        Fx.p(loc, Particle.EXPLOSION, 2, 0.5, 0.5, 0.5, 0); Fx.p(loc, Particle.FLAME, 50, 1, 1, 1, 0.15);
                        Fx.p(loc, Particle.LAVA, 15, 1, 0.5, 1, 0);
                        Fx.sound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.3f); BlockFx.scorch(p, loc, 2.6, Material.BLACKSTONE); Blasts.fire(p, loc, radius);
                        Fx.task(1, 5, k -> { Fx.ring(loc, radius * (k + 1) / 5.0, 20, FirePower::flame); return true; });
                        for (LivingEntity e : loc.getWorld().getNearbyLivingEntities(loc, radius)) {
                            if (e.getLocation().distanceSquared(loc) > radius * radius) continue;
                            if (Combat.hit(p, e, dmg)) { ignite(e, ft); Combat.push(e, Combat.away(loc, e.getLocation(), kb, 0.35)); }
                        }
                    });
            return true;
        }
    }

    static final class FlameDash extends Ability {
        FlameDash(Power p) { super(p, "flame_dash", "Flame Dash"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.4f);
            double cd = num("contact-damage", 2); int ft = (int) num("fire-ticks", 40), fr = (int) num("fire-resist-ticks", 60);
            if (fr > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, fr, 0, false, false, true)); // secondary only
            final Set<UUID> burned = new HashSet<>();
            Movement.dash(p, num("speed", 1.8), (int) num("ticks", 6), l -> {
                flame(l); Fx.p(l, Particle.SMALL_FLAME, 4, 0.3, 0.3, 0.3, 0.03); BlockFx.scorchAt(p, l, Material.BLACKSTONE);
                for (LivingEntity e : l.getWorld().getNearbyLivingEntities(l, 1.3)) {
                    if (burned.contains(e.getUniqueId()) || !Combat.targetable(p, e)) continue;
                    if (Combat.hit(p, e, cd)) { burned.add(e.getUniqueId()); ignite(e, ft); }
                }
            });
            return true;
        }
    }

    static final class InfernoRing extends Ability {
        InfernoRing(Power p) { super(p, "inferno_ring", "Inferno Ring"); }
        @Override public boolean cast(Player p) {
            Location c = p.getLocation().add(0, 0.2, 0);
            double dmg = num("damage", 3), kb = num("knockback", 0.9); int ft = (int) num("fire-ticks", 40);
            Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.5f); Fx.sound(c, Sound.ITEM_FIRECHARGE_USE, 1f, 0.6f);
            Waves.ring(p, c, num("radius", 6.5), 9, l -> { FirePower.flame(l); Fx.p(l.clone().add(0, 0.4, 0), Particle.FLAME, 1, 0.1, 0.2, 0.1, 0.02); if (BlockFx.chance(4)) BlockFx.scorchAt(p, l, Material.BLACKSTONE); if (BlockFx.chance(5)) Blasts.pillar(l, 4, Particle.FLAME); if (BlockFx.chance(14)) BlockFx.fireAt(p, l); },
                    (e, center) -> { if (Combat.hit(p, e, dmg)) { ignite(e, ft); Combat.push(e, Combat.away(center, e.getLocation(), kb, 0.3)); } });
            return true;
        }
    }

    static final class MeteorStrike extends Ability {
        MeteorStrike(Power p) { super(p, "meteor_strike", "Meteor Strike"); }
        @Override public boolean cast(Player p) {
            final Location t = Movement.targetPoint(p, num("range", 28));
            final double radius = num("radius", 4.5), dmg = num("damage", 8), kb = num("knockback", 1.3);
            final int ft = (int) num("fire-ticks", 80), delay = Math.max(6, (int) num("delay", 24));
            Fx.sound(t, Sound.ITEM_FIRECHARGE_USE, 1.2f, 0.5f);
            Fx.task(1, delay, k -> {
                if (!p.isOnline()) return false;
                double prog = (k + 1) / (double) delay;
                Fx.ring(t.clone().add(0, 0.15, 0), radius * (0.6 + 0.4 * Math.sin(k * 0.6)), 24, l -> { Fx.dust(l, RED, 1.4f, 1, 0); Fx.p(l, Particle.FLAME, 1, 0, 0, 0, 0.01); });
                Location m = t.clone().add(0, 22 * (1 - prog) + 0.5, 0);
                Fx.p(m, Particle.FLAME, 12, 0.5, 0.5, 0.5, 0.05); Fx.p(m, Particle.LAVA, 4, 0.4, 0.4, 0.4, 0);
                Fx.dust(m, ORANGE, 2.5f, 8, 0.5); Fx.p(m, Particle.LARGE_SMOKE, 3, 0.4, 0.4, 0.4, 0.02);
                return true;
            });
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                Fx.p(t, Particle.EXPLOSION, 6, radius / 2, 0.5, radius / 2, 0);
                Fx.p(t, Particle.FLAME, 120, radius / 2, 0.8, radius / 2, 0.2); Fx.p(t, Particle.LAVA, 30, radius / 2, 0.5, radius / 2, 0);
                Fx.sound(t, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.7f); BlockFx.crater(p, t, radius, 2, Material.MAGMA_BLOCK); Blasts.fire(p, t, radius * 1.7);
                Fx.task(1, 7, k -> { Fx.ring(t.clone().add(0, 0.2, 0), radius * (k + 1) / 7.0, 28, FirePower::flame); return true; });
                for (LivingEntity e : t.getWorld().getNearbyLivingEntities(t, radius)) {
                    if (e.getLocation().distanceSquared(t) > radius * radius) continue;
                    if (Combat.hit(p, e, dmg)) { ignite(e, ft); Combat.push(e, Combat.away(t, e.getLocation(), kb, 0.6)); }
                }
            }, delay);
            return true;
        }
    }
}
