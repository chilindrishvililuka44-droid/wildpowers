package net.wildcraft.wildpowers;

import java.util.*;
import org.bukkit.util.RayTraceResult;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class VoidPower extends Power {
    static final Color DEEP = Color.fromRGB(75, 0, 130), VIOLET = Color.fromRGB(150, 60, 220);

    public VoidPower() {
        super("void", "Void", "#6A1FB5");
        abilities.add(new VoidTeleport(this)); abilities.add(new VoidOrb(this)); abilities.add(new GravityField(this)); abilities.add(new VoidBeam(this));
    }

    @Override public Particle ambientParticle() { return Particle.REVERSE_PORTAL; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ENTITY_ENDERMAN_AMBIENT, 0.8f, 0.5f);
        Fx.p(c, Particle.REVERSE_PORTAL, 40, 0.6, 0.9, 0.6, 0.1);
        Fx.dust(c, DEEP, 1.6f, 14, 0.6); Fx.dust(c, VIOLET, 1.2f, 8, 0.6);
        // distortion: enchant glyphs drawn inward
        Fx.p(c.clone().add(0, 1, 0), Particle.ENCHANT, 40, 0.3, 0.3, 0.3, 1.5);
    }

    static void energy(Location l) { Fx.dust(l, DEEP, 1.4f, 2, 0.15); Fx.dust(l, VIOLET, 1f, 1, 0.15); Fx.p(l, Particle.REVERSE_PORTAL, 2, 0.1, 0.1, 0.1, 0.03); }

    static final class VoidTeleport extends Ability {
        VoidTeleport(Power p) { super(p, "void_teleport", "Void Teleport"); }
        @Override public boolean cast(Player p) {
            Location to = Movement.findSafe(p, num("range", 14));
            if (to == null) return fail(p, "No safe location ahead.");
            Location from = p.getLocation().add(0, 1, 0);
            if (!Movement.teleport(p, to)) return fail(p, "You can't teleport here.");
            Location now = p.getLocation().add(0, 1, 0);
            Fx.sound(from, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.6f); Fx.sound(now, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);
            Fx.p(from, Particle.REVERSE_PORTAL, 50, 0.4, 0.8, 0.4, 0.3);
            Fx.task(1, 6, t -> { Fx.ring(now.clone().add(0, -0.8 + t * 0.35, 0), 1.6 - t * 0.25, 16, VoidPower::energy); Fx.p(now, Particle.ENCHANT, 12, 0.3, 0.6, 0.3, 1.2); return true; });
            Fx.line(from, now, 0.6, VoidPower::energy);
            return true;
        }
    }

    static final class VoidOrb extends Ability {
        VoidOrb(Power p) { super(p, "void_orb", "Void Orb"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 0.6f, 0.5f);
            double r = num("radius", 5), dmg = num("damage", 2), pull = num("pull", 0.6); int dur = (int) num("duration", 20);
            Bolt.launch(p, p.getEyeLocation().getDirection(), num("speed", 0.9), num("range", 30), 0.9,
                    l -> { energy(l); Fx.p(l, Particle.ENCHANT, 3, 0.3, 0.3, 0.3, 0.5); },
                    (loc, hit) -> {
                        Fx.sound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.4f); BlockFx.sphere(p, loc, 2.8); Blasts.voidHole(loc, r);
                        Fx.p(loc, Particle.REVERSE_PORTAL, 60, 0.6, 0.6, 0.6, 0.4);
                        for (LivingEntity e : loc.getWorld().getNearbyLivingEntities(loc, 2.5)) Combat.hit(p, e, dmg);
                        Fx.zone(p, () -> loc.clone(), r, dur, 4, 0,
                                (c, t) -> {   // implosion rings
                                    double rr = Math.max(0.5, r * (1 - (t % 10) / 10.0));
                                    Fx.ring(c.clone().add(0, 0.5, 0), rr, 18, VoidPower::energy);
                                    Fx.p(c, Particle.PORTAL, 8, 0.4, 0.4, 0.4, 0.6);
                                },
                                (c, e) -> {
                                    Vector v = c.toVector().subtract(e.getLocation().toVector());
                                    if (v.lengthSquared() < 0.64) return;
                                    Combat.push(e, v.normalize().multiply(pull).setY(0.1));
                                });
                    });
            return true;
        }
    }

    static final class GravityField extends Ability {
        GravityField(Power p) { super(p, "gravity_field", "Gravity Field"); }
        @Override public boolean cast(Player p) {
            final Location target = Movement.targetPoint(p, num("range", 10)).add(0, 1.5, 0);
            double r = num("radius", 4); int dur = (int) num("duration", 100), st = (int) num("slow-ticks", 30), sa = (int) num("slow-amplifier", 1);
            Fx.sound(target, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 0.5f);
            Fx.zone(p, () -> target.clone(), r, dur, 10, 0,
                    (c, t) -> {
                        for (int i = 0; i < 6; i++) {   // shimmering shell
                            double th = Math.random() * Math.PI * 2, ph = Math.acos(2 * Math.random() - 1);
                            energy(c.clone().add(r * Math.sin(ph) * Math.cos(th), r * Math.cos(ph) * 0.6, r * Math.sin(ph) * Math.sin(th)));
                        }
                        Fx.ring(c.clone().add(0, Math.sin(t * 0.2) * r * 0.5, 0), r * 0.8, 20, l -> Fx.p(l, Particle.PORTAL, 1, 0, 0, 0, 0.2));
                    },
                    (c, e) -> { if (Combat.slow(e, st, sa)) { Fx.p(e.getLocation().add(0, 1, 0), Particle.ENCHANT, 15, 0.3, 0.6, 0.3, 1); Fx.sound(e.getLocation(), Sound.ENTITY_ENDERMAN_AMBIENT, 0.6f, 0.5f); } });
            return true;
        }
    }

    static final class VoidBeam extends Ability {
        VoidBeam(Power p) { super(p, "void_beam", "Void Beam"); }
        @Override public boolean cast(Player p) {
            int dur = (int) num("duration", 20), pulse = Math.max(2, (int) num("pulse-ticks", 4));
            double range = num("range", 20), dmg = num("damage", 2);
            Fx.sound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.5f, 1.5f);
            Fx.task(2, dur, t -> {
                if (!p.isOnline() || p.isDead()) return false;
                Location eye = p.getEyeLocation(); World w = p.getWorld(); Vector dir = eye.getDirection();
                RayTraceResult br = w.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
                double len = br == null ? range : br.getHitPosition().distance(eye.toVector());
                Location start = eye.clone().add(0, -0.3, 0).add(dir.clone().multiply(0.6));
                for (double d = 0; d <= len; d += 0.6) {
                    Location l = start.clone().add(dir.clone().multiply(d));
                    energy(l);
                    if (d % 1.2 < 0.6) Fx.p(l, Particle.ENCHANT, 1, 0.2, 0.2, 0.2, 0.4);
                }
                if (t % pulse == 0) {
                    Set<LivingEntity> targets = new LinkedHashSet<>();
                    for (double d = 0; d <= len; d += 1.0) {
                        Location l = start.clone().add(dir.clone().multiply(d));
                        for (LivingEntity e : w.getNearbyLivingEntities(l, 1.1)) if (Combat.targetable(p, e)) targets.add(e);
                    }
                    for (LivingEntity e : targets)
                        if (Combat.hit(p, e, dmg)) Fx.p(e.getLocation().add(0, 1, 0), Particle.REVERSE_PORTAL, 8, 0.3, 0.5, 0.3, 0.2);
                    Fx.sound(start, Sound.BLOCK_BEACON_AMBIENT, 0.6f, 1.6f);
                }
                return true;
            });
            return true;
        }
    }
}
