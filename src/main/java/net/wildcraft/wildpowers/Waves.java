package net.wildcraft.wildpowers;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class Waves {
    private Waves() {}

    /** Expanding ring; each entity is passed to `hit` once, when the ring reaches it. */
    public static void ring(Player owner, Location center, double maxR, int ticks, Consumer<Location> fx,
                            BiConsumer<LivingEntity, Location> hit) {
        final Set<java.util.UUID> done = new HashSet<>();
        Fx.task(1, ticks, t -> {
            if (!owner.isOnline()) return false;
            double r = Math.max(0.5, maxR * (t + 1) / ticks);
            Fx.ring(center, r, (int) (r * 9), fx);
            for (LivingEntity e : center.getWorld().getNearbyLivingEntities(center, maxR + 1, 3, maxR + 1)) {
                if (done.contains(e.getUniqueId())) continue;
                Location el = e.getLocation();
                double dx = el.getX() - center.getX(), dz = el.getZ() - center.getZ();
                if (Math.sqrt(dx * dx + dz * dz) > r + 0.6 || Math.abs(el.getY() - center.getY()) > 2.5) continue;
                if (!Combat.targetable(owner, e)) continue;
                done.add(e.getUniqueId());
                hit.accept(e, center);
            }
            return true;
        });
    }

    /** Ground-following wave moving forward; each entity hit once. */
    public static void forward(Player owner, Location origin, Vector dirH, double range, double speed, double halfWidth,
                               BiConsumer<Location, Integer> fx, BiConsumer<LivingEntity, Vector> hit) {
        final Vector d = dirH.clone().setY(0).normalize();
        final Vector side = new Vector(-d.getZ(), 0, d.getX());
        final Set<java.util.UUID> done = new HashSet<>();
        final Location[] front = {new Location(origin.getWorld(), origin.getX(), origin.getBlockY(), origin.getZ())};
        Fx.task(1, (int) Math.ceil(range / speed) + 1, t -> {
            if (!owner.isOnline()) return false;
            Location next = Movement.groundAt(front[0].clone().add(d.clone().multiply(speed)));
            if (next == null) return false;
            front[0] = next;
            for (double w = -halfWidth; w <= halfWidth; w += 0.7) fx.accept(next.clone().add(side.clone().multiply(w)), t);
            for (LivingEntity e : next.getWorld().getNearbyLivingEntities(next, halfWidth + 1, 2.5, halfWidth + 1)) {
                if (done.contains(e.getUniqueId())) continue;
                Vector rel = e.getLocation().toVector().subtract(next.toVector());
                if (Math.abs(rel.dot(d)) > 1.4 || Math.abs(rel.dot(side)) > halfWidth + 0.4 || Math.abs(rel.getY()) > 2.5) continue;
                if (!Combat.targetable(owner, e)) continue;
                done.add(e.getUniqueId());
                hit.accept(e, d);
            }
            return true;
        });
    }
}
