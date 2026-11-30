package net.wildcraft.wildpowers;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Entity-free projectile (ray-stepped). Cannot grief blocks; impact callback decides everything. */
public final class Bolt {
    private Bolt() {}

    public static void launch(Player owner, Vector dir, double speed, double range, double radius,
                              Consumer<Location> trail, BiConsumer<Location, LivingEntity> impact) {
        final Vector d = dir.clone().normalize();
        final Location pos = owner.getEyeLocation().add(d.clone().multiply(0.8)).subtract(0, 0.25, 0);
        final double[] travelled = {0};
        final int steps = Math.max(1, (int) Math.ceil(speed / 0.5));
        final double step = speed / steps;
        Fx.task(1, (int) Math.ceil(range / speed) + 3, t -> {
            if (!owner.isOnline()) return false;
            for (int i = 0; i < steps; i++) {
                Location next = pos.clone().add(d.clone().multiply(step));
                if (!next.getBlock().isPassable()) { impact.accept(pos.clone(), null); return false; }
                pos.add(d.clone().multiply(step));
                trail.accept(pos.clone());
                for (LivingEntity e : pos.getWorld().getNearbyLivingEntities(pos, radius)) {
                    if (Combat.targetable(owner, e)) { impact.accept(pos.clone(), e); return false; }
                }
                travelled[0] += step;
                if (travelled[0] >= range) { impact.accept(pos.clone(), null); return false; }
            }
            return true;
        });
    }
}
