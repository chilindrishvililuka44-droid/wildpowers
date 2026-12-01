package net.wildcraft.wildpowers;

import org.bukkit.util.Vector;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ShadowPower extends Power {
    static final Color BLACK = Color.fromRGB(20, 0, 30), PURPLE = Color.fromRGB(100, 0, 160);
    private static final Map<UUID, Long> CLOAKED = new HashMap<>();

    public ShadowPower() {
        super("shadow", "Shadow", "#8A2BE2");
        abilities.add(new ShadowStep(this)); abilities.add(new DarkBlast(this)); abilities.add(new ShadowCloak(this)); abilities.add(new ShadowBarrage(this));
    }

    @Override public Particle ambientParticle() { return Particle.LARGE_SMOKE; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ENTITY_ENDERMAN_STARE, 0.3f, 0.6f);
        Fx.p(c, Particle.LARGE_SMOKE, 14, 0.4, 0.7, 0.4, 0.02);
        Fx.p(c, Particle.PORTAL, 30, 0.5, 0.8, 0.5, 0.8);
        Fx.dust(c, BLACK, 1.6f, 10, 0.5); Fx.dust(c, PURPLE, 1.3f, 8, 0.5);
    }

    static void smoke(Location l) { Fx.p(l, Particle.LARGE_SMOKE, 2, 0.2, 0.2, 0.2, 0.01); Fx.dust(l, BLACK, 1.4f, 2, 0.2); Fx.dust(l, PURPLE, 1f, 1, 0.2); }

    public static boolean isCloaked(Player p) { return CLOAKED.containsKey(p.getUniqueId()); }

    public static void breakCloak(Player p) {
        if (CLOAKED.remove(p.getUniqueId()) != null) {
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
            Location c = p.getLocation().add(0, 1, 0);
            Fx.p(c, Particle.LARGE_SMOKE, 20, 0.4, 0.7, 0.4, 0.03); Fx.sound(c, Sound.ENTITY_ENDERMAN_TELEPORT, 0.4f, 0.7f);
        }
    }

    static final class ShadowStep extends Ability {
        ShadowStep(Power p) { super(p, "shadow_step", "Shadow Step"); }
        @Override public boolean cast(Player p) {
            Location to = Movement.findSafe(p, num("range", 9));
            if (to == null) return fail(p, "No room to step.");
            Location from = p.getLocation().add(0, 1, 0);
            if (!Movement.teleport(p, to)) return fail(p, "You can't teleport here.");
            Location now = p.getLocation().add(0, 1, 0);
            Fx.line(from, now, 0.5, ShadowPower::smoke);
            Fx.p(from, Particle.PORTAL, 40, 0.4, 0.8, 0.4, 1); Fx.p(now, Particle.PORTAL, 40, 0.4, 0.8, 0.4, 1);
            Fx.p(now, Particle.LARGE_SMOKE, 12, 0.3, 0.6, 0.3, 0.02);
            Fx.sound(from, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.1f); Fx.sound(now, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 0.9f);
            return true;
        }
    }

    static final class DarkBlast extends Ability {
        DarkBlast(Power p) { super(p, "dark_blast", "Dark Blast"); }
        @Override public boolean cast(Player p) {
            Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 0.4f, 1.6f);
            final org.bukkit.util.Vector dir = p.getEyeLocation().getDirection();
            double radius = num("radius", 1.8), dmg = num("damage", 4), kb = num("knockback", 1.0);
            Bolt.launch(p, dir, num("speed", 1.3), num("range", 28), 0.9,
                    l -> { smoke(l); Fx.p(l, Particle.PORTAL, 3, 0.15, 0.15, 0.15, 0.3); },
                    (loc, hit) -> {
                        Fx.p(loc, Particle.LARGE_SMOKE, 25, 0.6, 0.6, 0.6, 0.05); Fx.dust(loc, PURPLE, 1.8f, 20, 0.8);
                        Fx.p(loc, Particle.PORTAL, 40, 0.5, 0.5, 0.5, 1);
                        Fx.sound(loc, Sound.ENTITY_ENDERMAN_HURT, 0.8f, 0.6f); BlockFx.scorch(p, loc, 1.8, Material.BLACKSTONE); Blasts.shadow(loc, 2.2);
                        for (LivingEntity e : loc.getWorld().getNearbyLivingEntities(loc, radius)) {
                            if (Combat.hit(p, e, dmg)) Combat.push(e, Combat.away(loc, e.getLocation(), kb, 0.3));
                        }
                    });
            return true;
        }
    }

    static final class ShadowCloak extends Ability {
        ShadowCloak(Power p) { super(p, "shadow_cloak", "Shadow Cloak"); }
        @Override public boolean cast(Player p) {
            int dur = (int) num("duration", 80);
            final long until = System.currentTimeMillis() + dur * 50L;
            CLOAKED.put(p.getUniqueId(), until);
            p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, dur, 0, false, false, false));
            Location c = p.getLocation().add(0, 1, 0);
            Fx.p(c, Particle.LARGE_SMOKE, 30, 0.5, 0.8, 0.5, 0.03); Fx.sound(c, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.5f);
            Fx.task(4, dur, t -> {
                Long cur = CLOAKED.get(p.getUniqueId());
                if (cur == null || cur != until || !p.isOnline()) return false;
                smoke(p.getLocation().add(0, 0.6, 0)); return true;
            });
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Long cur = CLOAKED.get(p.getUniqueId());
                if (cur != null && cur == until) breakCloak(p);
            }, dur + 2L);
            return true;
        }
    }

    static final class ShadowBarrage extends Ability {
        ShadowBarrage(Power p) { super(p, "shadow_barrage", "Shadow Barrage"); }
        @Override public boolean cast(Player p) {
            int bolts = (int) num("bolts", 6), iv = Math.max(1, (int) num("interval", 3));
            double spread = num("spread", 0.12), dmg = num("damage", 3), kb = num("knockback", 0.3), radius = num("radius", 1.2), speed = num("speed", 1.6), range = num("range", 28);
            Fx.task(iv, bolts * iv, t -> {
                if (!p.isOnline() || p.isDead()) return false;
                Vector dir = p.getEyeLocation().getDirection().add(new Vector(Fx.rnd() * 2 * spread, Fx.rnd() * 2 * spread, Fx.rnd() * 2 * spread));
                Fx.sound(p.getLocation(), Sound.ENTITY_ENDERMAN_STARE, 0.3f, 1.8f);
                Bolt.launch(p, dir, speed, range, 0.8, ShadowPower::smoke, (loc, hit) -> {
                    Fx.p(loc, Particle.LARGE_SMOKE, 10, 0.3, 0.3, 0.3, 0.03); Fx.dust(loc, PURPLE, 1.4f, 8, 0.4);
                    for (LivingEntity e : loc.getWorld().getNearbyLivingEntities(loc, radius))
                        if (Combat.hit(p, e, dmg)) Combat.push(e, Combat.away(loc, e.getLocation(), kb, 0.15));
                });
                return true;
            });
            return true;
        }
    }
}
