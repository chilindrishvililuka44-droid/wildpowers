package net.wildcraft.wildpowers;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Consumer;

public final class Movement {
    private Movement() {}
    private static final Set<Material> DANGER = EnumSet.of(Material.MAGMA_BLOCK, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.FIRE, Material.SOUL_FIRE, Material.CACTUS, Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE,
            Material.POWDER_SNOW, Material.LAVA, Material.COBWEB);

    /** Velocity-based dash; physics still stops you at walls. */
    public static void dash(Player p, double speed, int ticks, Consumer<Location> trail) {
        Vector d = p.getLocation().getDirection();
        d.setY(Math.max(-0.3, Math.min(0.3, d.getY())));
        if (d.lengthSquared() < 1e-4) d = new Vector(0, 0, 1);
        final Vector dir = d.normalize();
        Fx.task(1, ticks, t -> {
            if (!p.isOnline() || p.isDead()) return false;
            double f = 1.0 - (t / (double) ticks) * 0.6;
            Vector v = dir.clone().multiply(speed * f);
            if (t == 0) v.setY(Math.max(v.getY(), 0.1));
            p.setVelocity(v);
            p.setFallDistance(0);
            trail.accept(p.getLocation().add(0, 0.9, 0));
            return true;
        });
    }

    public static boolean airborne(Player p) {
        Location l = p.getLocation();
        return l.clone().subtract(0, 0.3, 0).getBlock().isPassable() && l.clone().subtract(0, 1.2, 0).getBlock().isPassable();
    }

    private static boolean safe(Location f) {
        Block b = f.getBlock(), h = b.getRelative(0, 1, 0), g = b.getRelative(0, -1, 0);
        if (!f.getWorld().getWorldBorder().isInside(f)) return false;
        return b.isPassable() && !b.isLiquid() && h.isPassable() && !h.isLiquid() && g.getType().isSolid()
                && !DANGER.contains(g.getType()) && !DANGER.contains(b.getType()) && !DANGER.contains(h.getType());
    }

    /** Farthest safe standing spot along the look direction, or null. Never goes through solid blocks. */
    public static Location findSafe(Player p, double maxDist) {
        Location eye = p.getEyeLocation(); Vector dir = eye.getDirection();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir, maxDist, FluidCollisionMode.NEVER, true);
        double dist = r == null ? maxDist : Math.max(0, r.getHitPosition().distance(eye.toVector()) - 0.6);
        for (double d = dist; d >= 1.0; d -= 0.5) {
            Location c = eye.clone().add(dir.clone().multiply(d)).subtract(0, 1.62, 0);
            for (int dy = 0; dy >= -3; dy--) {
                Location f = c.clone().add(0, dy, 0);
                if (safe(f)) return new Location(f.getWorld(), f.getX(), f.getBlockY(), f.getZ(), eye.getYaw(), eye.getPitch());
            }
        }
        return null;
    }

    /** Teleport through Bukkit's event so region/teleport-blocking plugins can cancel it. */
    public static boolean teleport(Player p, Location to) {
        boolean ok = p.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN);
        if (ok) p.setFallDistance(0);
        return ok;
    }

    /** Where the player is looking (block hit or max range), snapped down to the ground. */
    public static Location targetPoint(Player p, double range) {
        Location eye = p.getEyeLocation(); Vector dir = eye.getDirection();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        Location t = r == null ? eye.clone().add(dir.clone().multiply(range)) : r.getHitPosition().toLocation(p.getWorld());
        if (r != null && r.getHitBlockFace() != null) t.add(r.getHitBlockFace().getDirection().multiply(0.1));
        for (int i = 0; i <= 6; i++) {
            Block b = t.clone().subtract(0, i, 0).getBlock();
            if (!b.isPassable()) return new Location(t.getWorld(), t.getX(), b.getY() + 1, t.getZ());
        }
        return t;
    }

    /** Ground-following step used by forward waves. Returns null at walls/cliffs. */
    public static Location groundAt(Location l) {
        Block b = l.getBlock();
        if (!b.isPassable()) {
            if (b.getRelative(0, 1, 0).isPassable() && b.getRelative(0, 2, 0).isPassable())
                return new Location(l.getWorld(), l.getX(), b.getY() + 1, l.getZ());
            return null;
        }
        for (int i = 0; i <= 2; i++)
            if (!b.getRelative(0, -1 - i, 0).isPassable()) return new Location(l.getWorld(), l.getX(), b.getY() - i, l.getZ());
        return null;
    }
}
