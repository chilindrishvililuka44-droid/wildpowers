package net.wildcraft.wildpowers;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class WindPower extends Power {
    static final Color WHITE = Color.fromRGB(255, 255, 255), SKY = Color.fromRGB(170, 220, 255);

    public WindPower() {
        super("wind", "Wind", "#BFEFFF");
        abilities.add(new WindBurst(this)); abilities.add(new Tornado(this)); abilities.add(new AirJump(this));
    }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.8f, 1.3f);
        Fx.p(c, Particle.CLOUD, 20, 0.5, 0.7, 0.5, 0.08); Fx.p(c, Particle.SWEEP_ATTACK, 2, 0.5, 0.4, 0.5, 0);
        Fx.dust(c, WHITE, 1.4f, 8, 0.5); Fx.dust(c, SKY, 1.4f, 8, 0.5);
        Fx.ring(p.getLocation().add(0, 0.3, 0), 1.2, 14, l -> Fx.p(l, Particle.CLOUD, 1, 0, 0.05, 0, 0.03));
    }

    static void gust(Location l) { Fx.p(l, Particle.CLOUD, 3, 0.2, 0.2, 0.2, 0.02); Fx.dust(l, WHITE, 1.1f, 1, 0.2); Fx.dust(l, SKY, 1f, 1, 0.2); }

    static final class WindBurst extends Ability {
        WindBurst(Power p) { super(p, "wind_burst", "Wind Burst"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 1.4f);
            int[] n = {0};
            Movement.dash(p, num("speed", 1.7), (int) num("ticks", 6), l -> { gust(l); if (n[0]++ % 2 == 0) Fx.p(l, Particle.SWEEP_ATTACK, 1, 0.2, 0.2, 0.2, 0); });
            return true;
        }
    }

    static final class Tornado extends Ability {
        Tornado(Power p) { super(p, "tornado", "Tornado"); }
        @Override public boolean cast(Player p) {
            double r = num("radius", 4.5), kb = num("knockback", 0.9), lift = num("lift", 0.35), dmg = num("damage", 0);
            int dur = (int) num("duration", 80), pulse = Math.max(2, (int) num("pulse-ticks", 10));
            Fx.sound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 0.6f);
            Fx.zone(p, () -> p.isDead() ? null : p.getLocation(), r, dur, pulse, 0,
                    (c, t) -> {
                        for (int k = 0; k < 9; k++) {
                            double rad = 0.4 + k * 0.35, a = t * 0.6 + k * 0.7;
                            Location l = c.clone().add(Math.cos(a) * rad, k * 0.4, Math.sin(a) * rad);
                            Fx.p(l, Particle.CLOUD, 1, 0.05, 0.05, 0.05, 0); Fx.dust(l, SKY, 1.2f, 1, 0.05);
                        }
                        if (t % 10 == 0) Fx.sound(c, Sound.ENTITY_PHANTOM_FLAP, 0.4f, 0.8f);
                    },
                    (c, e) -> { if (dmg <= 0 || Combat.hit(p, e, dmg)) Combat.push(e, Combat.away(c, e.getLocation(), kb, lift)); });
            return true;
        }
    }

    static final class AirJump extends Ability {
        AirJump(Power p) { super(p, "air_jump", "Air Jump"); }
        @Override public boolean cast(Player p) {
            if (flag("require-airborne", true) && !Movement.airborne(p)) return fail(p, "Air Jump needs you to be in the air.");
            Vector fwd = p.getLocation().getDirection().setY(0);
            Vector v = p.getVelocity();
            if (fwd.lengthSquared() > 1e-4) { fwd.normalize().multiply(num("forward", 0.3)); v.setX(v.getX() * 0.5 + fwd.getX()); v.setZ(v.getZ() * 0.5 + fwd.getZ()); }
            v.setY(num("power", 0.95));
            p.setVelocity(v); p.setFallDistance(0);
            Location f = p.getLocation().add(0, 0.2, 0);
            Fx.sound(f, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.8f, 1.5f);
            Fx.p(f, Particle.CLOUD, 25, 0.4, 0.1, 0.4, 0.06);
            Fx.task(1, 6, t -> { Fx.ring(f, 0.4 + t * 0.35, 16, l -> Fx.p(l, Particle.CLOUD, 1, 0, 0, 0, 0.02)); return true; });
            return true;
        }
    }
}
