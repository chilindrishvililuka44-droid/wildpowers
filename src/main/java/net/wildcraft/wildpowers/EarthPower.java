package net.wildcraft.wildpowers;

import org.bukkit.util.Vector;
import org.bukkit.entity.LivingEntity;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EarthPower extends Power {
    static final Color BROWN = Color.fromRGB(120, 80, 40), DKGREEN = Color.fromRGB(30, 80, 30);
    /** uuid -> {remaining absorb pool, expiry millis, reduction fraction} */
    private static final Map<UUID, double[]> SHIELDS = new HashMap<>();

    public EarthPower() {
        super("earth", "Earth", "#8B5A2B");
        abilities.add(new Earthquake(this)); abilities.add(new StoneShield(this)); abilities.add(new EarthPunch(this)); abilities.add(new BoulderThrow(this));
    }

    @Override public Particle ambientParticle() { return Particle.CRIT; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 0.3, 0);
        Fx.sound(c, Sound.BLOCK_STONE_BREAK, 1f, 0.6f);
        Fx.block(c, Material.STONE, 25, 0.6); Fx.block(c, Material.COARSE_DIRT, 15, 0.6);
        Fx.dust(c, BROWN, 1.5f, 10, 0.5); Fx.dust(c, DKGREEN, 1.3f, 8, 0.5);
        Fx.ring(p.getLocation().add(0, 0.1, 0), 1.3, 14, l -> Fx.block(l, Material.MOSS_BLOCK, 1, 0.1));
    }

    /** Ground material under a spot for block-crack particles. */
    static Material under(Location l) {
        Material m = l.clone().subtract(0, 1, 0).getBlock().getType();
        return (m.isSolid() && m.isBlock()) ? m : Material.STONE;
    }

    public static void clearShield(Player p) { SHIELDS.remove(p.getUniqueId()); }

    public static void absorb(Player p, EntityDamageEvent e) {
        double[] s = SHIELDS.get(p.getUniqueId());
        if (s == null) return;
        if (System.currentTimeMillis() > s[1]) { SHIELDS.remove(p.getUniqueId()); return; }
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c == EntityDamageEvent.DamageCause.VOID || c == EntityDamageEvent.DamageCause.KILL || c == EntityDamageEvent.DamageCause.SUICIDE) return;
        double abs = Math.min(s[0], e.getDamage() * s[2]);
        if (abs <= 0) return;
        e.setDamage(e.getDamage() - abs); s[0] -= abs;
        Location l = p.getLocation().add(0, 1, 0);
        Fx.block(l, Material.STONE, 14, 0.5); Fx.sound(l, Sound.BLOCK_STONE_BREAK, 0.8f, 0.8f);
        if (s[0] <= 0.01) {
            SHIELDS.remove(p.getUniqueId());
            Fx.block(l, Material.COBBLESTONE, 40, 0.8); Fx.sound(l, Sound.BLOCK_GRAVEL_BREAK, 1f, 0.6f);
        }
    }

    static final class Earthquake extends Ability {
        Earthquake(Power p) { super(p, "earthquake", "Earthquake"); }
        @Override public boolean cast(Player p) {
            Location c = p.getLocation().add(0, 0.2, 0);
            double dmg = num("damage", 3), kb = num("knockback", 1.1);
            Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.5f); Blasts.earth(p, c, 4.5); Fx.sound(c, Sound.BLOCK_STONE_BREAK, 1.5f, 0.5f);
            Waves.ring(p, c, num("radius", 7), 12, l -> {
                Fx.block(l.clone().add(0, 0.3, 0), under(l), 3, 0.25); Fx.dust(l, BROWN, 1.3f, 1, 0.1);
                if (BlockFx.chance(9)) BlockFx.breakGround(p, l, null, true);
            }, (e, center) -> { if (Combat.hit(p, e, dmg)) Combat.push(e, Combat.away(center, e.getLocation(), kb, 0.4)); });
            return true;
        }
    }

    static final class StoneShield extends Ability {
        StoneShield(Power p) { super(p, "stone_shield", "Stone Shield"); }
        @Override public boolean cast(Player p) {
            int dur = (int) num("duration", 140);
            SHIELDS.put(p.getUniqueId(), new double[]{num("absorb", 8), System.currentTimeMillis() + dur * 50L, num("reduction", 0.6)});
            Fx.sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.4f, 0.6f); Fx.sound(p.getLocation(), Sound.BLOCK_STONE_PLACE, 1f, 0.7f);
            Fx.task(2, dur, t -> {
                double[] s = SHIELDS.get(p.getUniqueId());
                if (s == null || !p.isOnline() || System.currentTimeMillis() > s[1]) return false;
                Location c = p.getLocation().add(0, 1, 0);
                for (int i = 0; i < 4; i++) {
                    double a = t * 0.25 + i * Math.PI / 2;
                    Location o = c.clone().add(Math.cos(a) * 1.3, Math.sin(t * 0.15 + i) * 0.5, Math.sin(a) * 1.3);
                    Fx.block(o, Material.STONE, 2, 0.1); Fx.dust(o, DKGREEN, 1f, 1, 0.1);
                }
                return true;
            });
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                double[] s = SHIELDS.get(p.getUniqueId());
                if (s != null && System.currentTimeMillis() >= s[1] - 50) { SHIELDS.remove(p.getUniqueId()); Fx.block(p.getLocation().add(0, 1, 0), Material.STONE, 25, 0.7); }
            }, dur + 2L);
            return true;
        }
    }

    static final class EarthPunch extends Ability {
        EarthPunch(Power p) { super(p, "earth_punch", "Earth Punch"); }
        @Override public boolean cast(Player p) {
            double dmg = num("damage", 4), kb = num("knockback", 0.9);
            Fx.sound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.6f);
            Waves.forward(p, p.getLocation(), p.getLocation().getDirection(), num("range", 11), 1.0, 1.3,
                    (pt, t) -> { Fx.block(pt.clone().add(0, 0.4, 0), under(pt), 6, 0.3); if (t % 3 == 0) Fx.sound(pt, Sound.BLOCK_STONE_BREAK, 0.6f, 0.7f); if (t % 2 == 0) BlockFx.breakGround(p, pt, null, true); },
                    (e, d) -> { if (Combat.hit(p, e, dmg)) Combat.push(e, d.clone().multiply(kb).setY(0.5)); });
            return true;
        }
    }

    static final class BoulderThrow extends Ability {
        BoulderThrow(Power p) { super(p, "boulder_throw", "Boulder Throw"); }
        @Override public boolean cast(Player p) {
            final Vector dir = p.getEyeLocation().getDirection().normalize();
            double radius = num("radius", 2.8), dmg = num("damage", 7), kb = num("knockback", 1.3);
            Fx.sound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.5f);
            Bolt.launch(p, dir, num("speed", 1.0), num("range", 30), 1.0,
                    l -> { Fx.block(l, Material.STONE, 6, 0.25); Fx.block(l, Material.COBBLESTONE, 3, 0.2); Fx.p(l, Particle.POOF, 1, 0.1, 0.1, 0.1, 0.02); },
                    (loc, hit) -> {
                        Fx.block(loc, Material.STONE, 60, 0.8); Fx.block(loc, Material.COARSE_DIRT, 25, 0.8);
                        Fx.p(loc, Particle.EXPLOSION, 1, 0, 0, 0, 0); BlockFx.crater(p, loc, radius, 2, null); Blasts.earth(p, loc, radius);
                        Fx.sound(loc, Sound.BLOCK_STONE_BREAK, 1.5f, 0.5f); Fx.sound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.8f);
                        for (LivingEntity e : loc.getWorld().getNearbyLivingEntities(loc, radius))
                            if (Combat.hit(p, e, dmg)) Combat.push(e, Combat.away(loc, e.getLocation(), kb, 0.5));
                    });
            return true;
        }
    }
}
