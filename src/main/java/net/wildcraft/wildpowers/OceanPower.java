package net.wildcraft.wildpowers;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class OceanPower extends Power {
    static final Color BLUE = Color.fromRGB(30, 100, 255), CYAN = Color.fromRGB(0, 230, 255);

    public OceanPower() {
        super("ocean", "Ocean", "#00BFFF");
        abilities.add(new WaterBlast(this)); abilities.add(new TidalWave(this)); abilities.add(new AquaEscape(this)); abilities.add(new Maelstrom(this));
    }

    @Override public Particle ambientParticle() { return Particle.BUBBLE_POP; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ENTITY_PLAYER_SPLASH, 0.8f, 1.2f);
        Fx.p(c, Particle.SPLASH, 30, 0.5, 0.7, 0.5, 0.1); Fx.p(c, Particle.BUBBLE_POP, 20, 0.5, 0.7, 0.5, 0.05);
        Fx.dust(c, BLUE, 1.4f, 10, 0.5); Fx.dust(c, CYAN, 1.4f, 10, 0.5);
        Fx.ring(p.getLocation().add(0, 0.2, 0), 1.2, 16, l -> Fx.p(l, Particle.FISHING, 1, 0, 0.1, 0, 0.02));
    }

    static void water(Location l) {
        Fx.p(l, Particle.SPLASH, 3, 0.2, 0.2, 0.2, 0.05); Fx.p(l, Particle.BUBBLE_POP, 2, 0.2, 0.2, 0.2, 0.02);
        Fx.dust(l, BLUE, 1.2f, 1, 0.2); Fx.dust(l, CYAN, 1f, 1, 0.2);
    }

    static final class WaterBlast extends Ability {
        WaterBlast(Power p) { super(p, "water_blast", "Water Blast"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1f, 1.2f);
            final Vector dir = p.getEyeLocation().getDirection().normalize();
            double radius = num("radius", 2.2), dmg = num("damage", 3), kb = num("knockback", 1.3);
            Bolt.launch(p, dir, num("speed", 1.3), num("range", 28), 0.9, OceanPower::water,
                    (loc, hit) -> {
                        Fx.p(loc, Particle.SPLASH, 60, 0.8, 0.8, 0.8, 0.3); Fx.p(loc, Particle.BUBBLE_POP, 30, 0.8, 0.8, 0.8, 0.1);
                        Fx.sound(loc, Sound.ENTITY_GENERIC_SPLASH, 1.2f, 0.9f); BlockFx.scorch(p, loc, 2.2, Material.MUD); Blasts.water(loc, radius * 1.4);
                        Fx.task(1, 4, k -> { Fx.ring(loc, radius * (k + 1) / 4.0, 18, OceanPower::water); return true; });
                        for (LivingEntity e : loc.getWorld().getNearbyLivingEntities(loc, radius)) {
                            if (Combat.hit(p, e, dmg)) { e.setFireTicks(0); Combat.push(e, dir.clone().setY(0).normalize().multiply(kb).setY(0.3)); }
                        }
                    });
            return true;
        }
    }

    static final class TidalWave extends Ability {
        TidalWave(Power p) { super(p, "tidal_wave", "Tidal Wave"); }
        @Override public boolean cast(Player p) {
            double dmg = num("damage", 2), kb = num("knockback", 1.2);
            Fx.sound(p.getLocation(), Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.7f);
            Waves.forward(p, p.getLocation(), p.getLocation().getDirection(), num("range", 13), num("speed", 0.9), num("width", 2.8),
                    (pt, t) -> {
                        for (double h = 0; h <= 1.4; h += 0.7) { Location l = pt.clone().add(0, h, 0); Fx.p(l, Particle.SPLASH, 2, 0.2, 0.1, 0.2, 0.05); Fx.dust(l, h > 0.5 ? CYAN : BLUE, 1.3f, 1, 0.15); }
                        Fx.p(pt.clone().add(0, 1.5, 0), Particle.BUBBLE_POP, 1, 0.2, 0.1, 0.2, 0);
                        if (t % 4 == 0) Fx.sound(pt, Sound.BLOCK_WATER_AMBIENT, 0.7f, 1f);
                        if (t % 2 == 0) BlockFx.scorchAt(p, pt, Material.MUD);
                    },
                    (e, d) -> { if (Combat.hit(p, e, dmg)) { e.setFireTicks(0); Combat.push(e, d.clone().multiply(kb).setY(0.3)); } });
            return true;
        }
    }

    static final class AquaEscape extends Ability {
        AquaEscape(Power p) { super(p, "aqua_escape", "Aqua Escape"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_DOLPHIN_SPLASH, 1f, 1.5f);
            p.setFireTicks(0); // secondary: douses you
            Fx.p(p.getLocation().add(0, 1, 0), Particle.SPLASH, 40, 0.5, 0.8, 0.5, 0.2);
            Movement.dash(p, num("speed", 1.6), (int) num("ticks", 6), l -> { water(l); Fx.p(l, Particle.FALLING_WATER, 2, 0.3, 0.3, 0.3, 0); });
            return true;
        }
    }

    static final class Maelstrom extends Ability {
        Maelstrom(Power p) { super(p, "maelstrom", "Maelstrom"); }
        @Override public boolean cast(Player p) {
            final Location c0 = Movement.targetPoint(p, num("range", 14)).add(0, 0.3, 0);
            double r = num("radius", 4.5), dmg = num("damage", 1.5), pull = num("pull", 0.5);
            int dur = (int) num("duration", 80), pulse = Math.max(2, (int) num("pulse-ticks", 10));
            Fx.sound(c0, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.5f);
            Fx.zone(p, () -> c0.clone(), r, dur, pulse, 0,
                    (c, t) -> {
                        for (int arm = 0; arm < 3; arm++) for (int k = 0; k < 6; k++) {
                            double rad = r * (1 - k / 7.0), a = t * 0.5 + arm * 2.094 + k * 0.6;
                            water(c.clone().add(Math.cos(a) * rad, 0.2 + k * 0.15, Math.sin(a) * rad));
                        }
                    },
                    (c, e) -> {
                        Combat.hit(p, e, dmg);
                        Vector v = c.toVector().subtract(e.getLocation().toVector()).setY(0);
                        if (v.lengthSquared() > 0.5) Combat.push(e, v.normalize().multiply(pull).setY(0.1));
                    });
            return true;
        }
    }
}
