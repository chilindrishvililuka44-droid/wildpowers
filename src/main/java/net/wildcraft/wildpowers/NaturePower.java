package net.wildcraft.wildpowers;

import org.bukkit.util.Vector;
import org.bukkit.util.RayTraceResult;
import org.bukkit.entity.LivingEntity;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityRegainHealthEvent;

public final class NaturePower extends Power {
    static final Color GREEN = Color.fromRGB(60, 200, 60), DARK = Color.fromRGB(20, 120, 30);

    public NaturePower() {
        super("nature", "Nature", "#3CC83C");
        abilities.add(new NatureBurst(this)); abilities.add(new RootTrap(this)); abilities.add(new NatureRegeneration(this)); abilities.add(new VineWhip(this));
    }

    @Override public Particle ambientParticle() { return Particle.HAPPY_VILLAGER; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ITEM_BONE_MEAL_USE, 1f, 0.9f);
        Fx.p(c, Particle.HAPPY_VILLAGER, 20, 0.6, 0.8, 0.6, 0.1);
        Fx.p(c, Particle.CHERRY_LEAVES, 16, 0.7, 0.9, 0.7, 0.05);
        Fx.block(c, Material.POPPY, 10, 0.6);
        Fx.ring(p.getLocation().add(0, 0.1, 0), 1.3, 14, l -> Fx.p(l, Particle.COMPOSTER, 1, 0, 0.3, 0, 0.02));
    }

    static void leafy(Location l) {
        Fx.dust(l, GREEN, 1.2f, 2, 0.15); Fx.p(l, Particle.HAPPY_VILLAGER, 1, 0.1, 0.1, 0.1, 0);
        if (Math.random() < 0.3) Fx.p(l, Particle.CHERRY_LEAVES, 1, 0.1, 0.1, 0.1, 0);
    }

    static final class NatureBurst extends Ability {
        NatureBurst(Power p) { super(p, "nature_burst", "Nature Burst"); }
        @Override public boolean cast(Player p) {
            Location c = p.getLocation().add(0, 0.2, 0);
            double dmg = num("damage", 3), kb = num("knockback", 0.9);
            Fx.sound(c, Sound.BLOCK_GRASS_BREAK, 1.2f, 0.7f); Blasts.nature(p, c, 5);
            Waves.ring(p, c, num("radius", 6), 8, l -> { leafy(l); Fx.block(l, Material.OAK_LEAVES, 1, 0.1); if (BlockFx.chance(3)) BlockFx.plant(p, l, BlockFx.flower()); },
                    (e, center) -> { if (Combat.hit(p, e, dmg)) Combat.push(e, Combat.away(center, e.getLocation(), kb, 0.3)); });
            return true;
        }
    }

    static final class RootTrap extends Ability {
        RootTrap(Power p) { super(p, "root_trap", "Root Trap"); }
        @Override public boolean cast(Player p) {
            final Location target = Movement.targetPoint(p, num("range", 14));
            double r = num("radius", 2.5); int dur = (int) num("duration", 100), st = (int) num("slow-ticks", 40), sa = (int) num("slow-amplifier", 2);
            Fx.sound(target, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.2f, 0.6f);
            Fx.zone(p, () -> target.clone(), r, dur, 10, 6,
                    (c, t) -> {
                        double grow = Math.min(1.6, 0.25 + t * 0.06);   // roots/vines grow upward
                        Fx.ring(c, r, 16, l -> { for (double h = 0; h <= grow; h += 0.5) Fx.block(l.clone().add(0, h, 0), Material.MANGROVE_ROOTS, 1, 0.1); });
                        Fx.ring(c, r * 0.5, 8, l -> { Fx.block(l.clone().add(0, grow * 0.7, 0), Material.VINE, 1, 0.1); leafy(l.clone().add(0, grow, 0)); });
                        Fx.p(c.clone().add(0, 0.2, 0), Particle.COMPOSTER, 2, r / 2, 0.1, r / 2, 0);
                        if (BlockFx.chance(4)) BlockFx.scorchAt(p, c.clone().add((Math.random() - .5) * r * 2, 0, (Math.random() - .5) * r * 2), Material.MOSS_BLOCK);
                    },
                    (c, e) -> { if (Combat.slow(e, st, sa)) { Fx.p(e.getLocation().add(0, 0.2, 0), Particle.HAPPY_VILLAGER, 10, 0.4, 0.2, 0.4, 0); Fx.sound(e.getLocation(), Sound.BLOCK_VINE_BREAK, 1f, 0.8f); } });
            return true;
        }
    }

    static final class NatureRegeneration extends Ability {
        NatureRegeneration(Power p) { super(p, "nature_regeneration", "Nature Regeneration"); }
        @Override public boolean cast(Player p) {
            var attr = p.getAttribute(Attribute.MAX_HEALTH);
            double max = attr == null ? 20 : attr.getValue();
            if (p.getHealth() >= max - 0.01) return fail(p, "You are already at full health.");
            double total = num("heal", 6); int pulses = Math.max(1, (int) num("pulses", 4)), iv = Math.max(1, (int) num("interval", 10));
            Fx.sound(p.getLocation(), Sound.BLOCK_AZALEA_LEAVES_BREAK, 1f, 1.2f);
            Fx.task(iv, pulses * iv, t -> {
                if (!p.isOnline() || p.isDead()) return false;
                double room = (attr == null ? 20 : attr.getValue()) - p.getHealth();
                double amt = Math.min(total / pulses, room);
                if (amt > 0) p.heal(amt, EntityRegainHealthEvent.RegainReason.CUSTOM);
                Location c = p.getLocation().add(0, 1, 0);
                Fx.p(c, Particle.HAPPY_VILLAGER, 12, 0.5, 0.8, 0.5, 0); Fx.p(c, Particle.CHERRY_LEAVES, 6, 0.6, 0.9, 0.6, 0.02);
                Fx.ring(p.getLocation().add(0, 0.1 + t * 0.03, 0), 0.9, 12, l -> Fx.dust(l, GREEN, 1.1f, 1, 0));
                return room > 0;
            });
            return true;
        }
    }

    static final class VineWhip extends Ability {
        VineWhip(Power p) { super(p, "vine_whip", "Vine Whip"); }
        @Override public boolean cast(Player p) {
            double range = num("range", 12);
            Location eye = p.getEyeLocation(); World w = p.getWorld();
            RayTraceResult r = w.rayTraceEntities(eye, eye.getDirection(), range, 0.7, e -> e instanceof LivingEntity le && Combat.targetable(p, le));
            if (r == null || !(r.getHitEntity() instanceof LivingEntity t)) return fail(p, "No target in range.");
            RayTraceResult br = w.rayTraceBlocks(eye, eye.getDirection(), r.getHitPosition().distance(eye.toVector()), FluidCollisionMode.NEVER, true);
            if (br != null) return fail(p, "Something is blocking the way.");
            Location from = eye.clone().add(0, -0.4, 0), to = t.getLocation().add(0, 1, 0);
            Fx.sound(from, Sound.BLOCK_VINE_BREAK, 1.2f, 0.7f); Fx.sound(from, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 0.7f);
            Fx.line(from, to, 0.4, l -> { Fx.block(l, Material.VINE, 2, 0.1); leafy(l); });
            if (Combat.hit(p, t, num("damage", 5))) {
                Vector v = p.getLocation().toVector().subtract(t.getLocation().toVector()).setY(0);
                if (v.lengthSquared() > 2.25) Combat.push(t, v.normalize().multiply(num("pull", 1.1)).setY(0.25));
                Combat.slow(t, (int) num("slow-ticks", 20), (int) num("slow-amplifier", 1));
                Fx.p(to, Particle.HAPPY_VILLAGER, 15, 0.4, 0.5, 0.4, 0);
            }
            return true;
        }
    }
}
