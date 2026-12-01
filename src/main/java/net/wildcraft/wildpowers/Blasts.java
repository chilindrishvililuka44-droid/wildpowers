package net.wildcraft.wildpowers;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import java.util.function.Consumer;

/** Big multi-stage impact animations. Purely visual except BlockFx calls (temporary, restored). */
public final class Blasts {
    private Blasts() {}
    private static final double TAU = Math.PI * 2;

    private static void shell(Location c, double rad, int pts, Consumer<Location> f) {
        int n = Math.max(12, (int) (pts * Fx.density()));
        for (int i = 0; i < n; i++) {
            double y = 1 - 2.0 * (i + .5) / n, r = Math.sqrt(1 - y * y), th = Math.PI * (1 + Math.sqrt(5)) * i;
            f.accept(c.clone().add(Math.cos(th) * r * rad, y * rad, Math.sin(th) * r * rad));
        }
    }

    public static void pillar(Location base, double h, Particle p) {
        for (double y = 0; y <= h; y += 0.6) Fx.p(base.clone().add(0, y, 0), p, 2, .15, .1, .15, .02);
    }

    /** Real fire blast: expanding fireball shell, ground shockwave, smoke plume and temporary real fire patches. */
    public static void fire(Player p, Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 0.7f); Fx.sound(c, Sound.ENTITY_BLAZE_SHOOT, 1f, 0.5f); Fx.sound(c, Sound.ITEM_FIRECHARGE_USE, 1f, 0.6f);
        Fx.p(c, Particle.EXPLOSION, 3, r * .3, r * .2, r * .3, 0);
        Fx.task(1, 10, t -> {
            double k = (t + 1) / 10.0, rad = r * (0.35 + 0.9 * k);
            shell(c, rad, 70, l -> { Fx.p(l, Particle.FLAME, 1, .05, .05, .05, .02); if (BlockFx.chance(4)) Fx.p(l, Particle.LAVA, 1, 0, 0, 0, 0); });
            if (t < 6) shell(c, rad * .6, 30, l -> Fx.p(l, Particle.SMALL_FLAME, 1, .1, .1, .1, .02));
            Fx.ring(c.clone().add(0, .2, 0), r * 1.4 * k + 1, Math.max(20, (int) (r * 14)), l -> { Fx.p(l, Particle.FLAME, 1, .1, .15, .1, .04); if (BlockFx.chance(3)) Fx.p(l, Particle.LARGE_SMOKE, 1, .1, .2, .1, .02); });
            Fx.p(c.clone().add(0, k * r * 1.6, 0), Particle.LARGE_SMOKE, 6, r * .25, .3, r * .25, .02);
            Fx.p(c.clone().add(0, rad * .6 + k * r * 2, 0), Particle.CAMPFIRE_COSY_SMOKE, 2, .3, .3, .3, .03);
            return true;
        });
        for (int i = 0; i < 14; i++) {
            double a = Math.random() * TAU, d = Math.random() * r * 1.4;
            BlockFx.fireAt(p, c.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d));
        }
    }

    public static void lightning(Player p, Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 1.2f);
        Fx.task(1, 8, t -> {
            double k = (t + 1) / 8.0;
            if (t < 3) for (double y = 0; y < 24; y += 1.2) Fx.p(c.clone().add(0, y, 0), Particle.ELECTRIC_SPARK, 2, .15, .1, .15, .05);
            Fx.ring(c.clone().add(0, .2, 0), r * 1.6 * k, 26, l -> ThunderPower.spark(l));
            for (int i = 0; i < 6; i++) { double a = Math.random() * TAU; Fx.arc(c.clone().add(0, .4, 0), c.clone().add(Math.cos(a) * r * 1.6 * k, .3, Math.sin(a) * r * 1.6 * k), ThunderPower::spark); }
            return true;
        });
    }

    public static void shadow(Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.ENTITY_WITHER_SHOOT, .6f, .6f);
        Fx.task(1, 8, t -> {
            double k = (t + 1) / 8.0;
            for (int i = 0; i < 8; i++) {
                double a = i * TAU / 8 + k * 2, d = r * 1.5 * k, w = Math.sin(k * 6 + i) * .4;
                Location l = c.clone().add(Math.cos(a) * d + w, 0.3 + Math.sin(k * 3) * .6, Math.sin(a) * d + w);
                ShadowPower.smoke(l); Fx.p(l, Particle.SQUID_INK, 1, .05, .05, .05, .01);
            }
            Fx.p(c.clone().add(0, k * 2, 0), Particle.LARGE_SMOKE, 8, r * .3, .3, r * .3, .02);
            return true;
        });
    }

    public static void earth(Player p, Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.BLOCK_STONE_BREAK, 1.5f, .5f); Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, .6f, .6f);
        Material m = EarthPower.under(c);
        for (int i = 0; i < 10; i++) {
            double a = Math.random() * TAU, d = r * (.3 + Math.random() * .8), h = 3 + Math.random() * 3;
            Location b = c.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Fx.task(1, 6, t -> { Fx.block(b.clone().add(0, h * (t + 1) / 6, 0), m, 8, .35); Fx.p(b, Particle.POOF, 1, .3, .1, .3, .02); return true; });
            if (i % 2 == 0) BlockFx.breakGround(p, b, null, true);
        }
        Fx.ring(c.clone().add(0, .2, 0), r, 24, l -> Fx.block(l, m, 3, .2));
    }

    public static void water(Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.ENTITY_GENERIC_SPLASH, 1.3f, .8f); Fx.sound(c, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, .8f, .6f);
        Fx.task(1, 9, t -> {
            double k = (t + 1) / 9.0;
            for (int i = 0; i < 12; i++) {
                double a = i * TAU / 12, d = r * 1.2 * k, h = Math.sin(k * Math.PI) * r * .8;
                Location l = c.clone().add(Math.cos(a) * d, h, Math.sin(a) * d);
                Fx.p(l, Particle.SPLASH, 3, .1, .1, .1, .05); Fx.p(l, Particle.BUBBLE_POP, 1, .1, .1, .1, 0); OceanPower.water(l);
            }
            Fx.ring(c.clone().add(0, .2, 0), r * 1.5 * k, 22, l -> Fx.p(l, Particle.SPLASH, 2, .1, .05, .1, .05));
            return true;
        });
    }

    public static void voidHole(Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, .4f); Fx.sound(c, Sound.BLOCK_END_PORTAL_SPAWN, .5f, 1.6f);
        Fx.task(1, 14, t -> {
            double k = (t + 1) / 14.0;
            for (int arm = 0; arm < 3; arm++) for (int j = 0; j < 5; j++) {
                double rad = r * (1 - k) * (1 + j * .25), a = k * 9 + arm * TAU / 3 + j * .5;
                VoidPower.energy(c.clone().add(Math.cos(a) * rad, (j - 2) * .25, Math.sin(a) * rad));
            }
            Fx.p(c, Particle.PORTAL, 10, .3, .3, .3, .8);
            if (t % 4 == 0) Fx.ring(c, r * (1 - k) + .5, 18, l -> Fx.p(l, Particle.REVERSE_PORTAL, 1, 0, .1, 0, .02));
            return true;
        });
    }

    public static void nature(Player p, Location c0, double r) {
        final Location c = c0.clone();
        Fx.sound(c, Sound.BLOCK_AZALEA_LEAVES_BREAK, 1.2f, .8f); Fx.sound(c, Sound.ITEM_BONE_MEAL_USE, 1f, .7f);
        Fx.task(1, 10, t -> {
            double k = (t + 1) / 10.0;
            for (int i = 0; i < 8; i++) {
                double a = i * TAU / 8 + k, d = r * .8;
                Location b = c.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
                Fx.block(b.clone().add(0, k * 4, 0), Material.VINE, 2, .2); Fx.p(b.clone().add(0, k * 4, 0), Particle.CHERRY_LEAVES, 2, .3, .3, .3, .02);
            }
            Fx.ring(c.clone().add(0, .2, 0), r * 1.3 * k, 22, l -> { NaturePower.leafy(l); if (BlockFx.chance(6)) BlockFx.plant(p, l, BlockFx.flower()); });
            return true;
        });
    }

    public static void wind(Location c0, double r) {
        final Location c = c0.clone().add(0, 1, 0);
        Fx.sound(c, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1.2f, .8f);
        Fx.task(1, 8, t -> {
            double k = (t + 1) / 8.0;
            for (int s = 0; s < 3; s++) Fx.ring(c.clone().add(0, s * .5 - .5, 0), r * k + s * .4, 20, l -> { WindPower.gust(l); if (BlockFx.chance(4)) Fx.p(l, Particle.SWEEP_ATTACK, 1, 0, 0, 0, 0); });
            return true;
        });
    }
}
