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
        abilities.add(new Fireball(this)); abilities.add(new FlameDash(this)); abilities.add(new InfernoRing(this));
    }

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
                    FirePower::flame,
                    (loc, hit) -> {
                        Fx.p(loc, Particle.EXPLOSION, 2, 0.5, 0.5, 0.5, 0); Fx.p(loc, Particle.FLAME, 50, 1, 1, 1, 0.15);
                        Fx.p(loc, Particle.LAVA, 15, 1, 0.5, 1, 0);
                        Fx.sound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.3f);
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
                flame(l); Fx.p(l, Particle.SMALL_FLAME, 4, 0.3, 0.3, 0.3, 0.03);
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
            Waves.ring(p, c, num("radius", 6.5), 9, l -> { FirePower.flame(l); Fx.p(l.clone().add(0, 0.4, 0), Particle.FLAME, 1, 0.1, 0.2, 0.1, 0.02); },
                    (e, center) -> { if (Combat.hit(p, e, dmg)) { ignite(e, ft); Combat.push(e, Combat.away(center, e.getLocation(), kb, 0.3)); } });
            return true;
        }
    }
}
