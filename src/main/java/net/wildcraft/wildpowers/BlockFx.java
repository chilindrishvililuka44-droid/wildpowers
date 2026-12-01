package net.wildcraft.wildpowers;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Temporary world effects: craters, scorched ground, flying debris. Only natural terrain blocks are touched
 * and every change is restored automatically (also on shutdown). Nothing is ever dropped or placed permanently.
 */
public final class BlockFx {
    private BlockFx() {}
    private record Key(UUID w, int x, int y, int z) {}
    private record Saved(BlockData orig, Material temp, long at) {}
    private static final Map<Key, Saved> SAVED = new HashMap<>();
    private static final ArrayDeque<Key> QUEUE = new ArrayDeque<>();
    private static int debrisBudget = 0, blockBudget = 0;
    private static NamespacedKey DEBRIS;
    private static final Set<Material> NATURAL = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT, Material.PODZOL,
            Material.MYCELIUM, Material.ROOTED_DIRT, Material.MUD, Material.CLAY, Material.SAND, Material.RED_SAND, Material.SANDSTONE,
            Material.RED_SANDSTONE, Material.GRAVEL, Material.STONE, Material.COBBLESTONE, Material.ANDESITE, Material.DIORITE,
            Material.GRANITE, Material.DEEPSLATE, Material.TUFF, Material.CALCITE, Material.NETHERRACK, Material.BLACKSTONE,
            Material.BASALT, Material.SMOOTH_BASALT, Material.SNOW_BLOCK, Material.END_STONE, Material.MOSS_BLOCK, Material.TERRACOTTA,
            Material.MAGMA_BLOCK, Material.DIRT_PATH, Material.DRIPSTONE_BLOCK, Material.SOUL_SAND, Material.SOUL_SOIL);
    private static final Material[] FLOWERS = {Material.POPPY, Material.DANDELION, Material.CORNFLOWER, Material.AZURE_BLUET, Material.OXEYE_DAISY, Material.ALLIUM};

    public static void start(WildPowers pl) {
        DEBRIS = new NamespacedKey(pl, "wp_debris");
        Bukkit.getScheduler().runTaskTimer(pl, () -> {
            debrisBudget = 0; blockBudget = 0;
            long now = System.currentTimeMillis();
            while (!QUEUE.isEmpty()) {
                Key k = QUEUE.peekFirst(); Saved s = SAVED.get(k);
                if (s == null) { QUEUE.pollFirst(); continue; }
                if (s.at() > now) break;
                QUEUE.pollFirst(); restore(k, s);
            }
        }, 10L, 10L);
    }

    public static void restoreAll() {
        for (Map.Entry<Key, Saved> e : new ArrayList<>(SAVED.entrySet())) restore(e.getKey(), e.getValue());
        QUEUE.clear();
    }

    private static void restore(Key k, Saved s) {
        SAVED.remove(k);
        World w = Bukkit.getWorld(k.w());
        if (w == null) return;
        Block b = w.getBlockAt(k.x(), k.y(), k.z());
        if (b.getType() == s.temp()) b.setBlockData(s.orig(), false);   // only if nobody changed it since
    }

    private static org.bukkit.configuration.file.FileConfiguration cfg() { return WildPowers.get().getConfig(); }
    public static boolean chance(int oneIn) { return ThreadLocalRandom.current().nextInt(Math.max(1, oneIn)) == 0; }
    public static Material flower() { return FLOWERS[ThreadLocalRandom.current().nextInt(FLOWERS.length)]; }
    public static boolean isDebris(Entity e) { return DEBRIS != null && e.getPersistentDataContainer().has(DEBRIS, PersistentDataType.BYTE); }

    private static boolean allowed(Player p, Block b) {
        double sr = cfg().getDouble("world-effects.protected-spawn-radius", 240);
        Location sp = b.getWorld().getSpawnLocation();
        if (Math.hypot(b.getX() - sp.getX(), b.getZ() - sp.getZ()) < sr) return false;
        if (cfg().getBoolean("world-effects.check-protection", false)) {
            BlockBreakEvent ev = new BlockBreakEvent(b, p);
            ev.setDropItems(false);
            Bukkit.getPluginManager().callEvent(ev);
            if (ev.isCancelled()) return false;
        }
        return true;
    }

    /** Temporarily replaces a block. natural=true: must be natural terrain; false: must be air (used for plants). */
    private static boolean change(Player p, Block b, Material to, boolean natural) {
        if (!cfg().getBoolean("world-effects.enabled", true)) return false;
        if (blockBudget >= cfg().getInt("world-effects.max-blocks-per-burst", 400)) return false;
        Key k = new Key(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        if (SAVED.containsKey(k)) return false;
        Material m = b.getType();
        if (natural ? !NATURAL.contains(m) : !m.isAir()) return false;
        if (m == to || !allowed(p, b)) return false;
        SAVED.put(k, new Saved(b.getBlockData(), to, System.currentTimeMillis() + cfg().getInt("world-effects.restore-seconds", 15) * 1000L));
        QUEUE.addLast(k);
        b.setType(to, false);
        blockBudget++;
        return true;
    }

    private static Block top(Location l) {
        World w = l.getWorld();
        for (int dy = 3; dy >= -5; dy--) {
            Block b = w.getBlockAt(l.getBlockX(), l.getBlockY() + dy, l.getBlockZ());
            if (b.getType().isSolid() && b.getRelative(BlockFace.UP).isPassable() && !b.getRelative(BlockFace.UP).isLiquid()) return b;
        }
        return null;
    }

    private static void debris(Location at, BlockData bd) {
        if (!cfg().getBoolean("world-effects.debris", true) || debrisBudget >= cfg().getInt("world-effects.max-debris", 24)) return;
        debrisBudget++;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        FallingBlock fb = at.getWorld().spawnFallingBlock(at, bd);
        fb.setDropItem(false); fb.setHurtEntities(false); fb.setPersistent(false);
        fb.getPersistentDataContainer().set(DEBRIS, PersistentDataType.BYTE, (byte) 1);
        fb.setVelocity(new Vector((r.nextDouble() - .5) * .6, .35 + r.nextDouble() * .5, (r.nextDouble() - .5) * .6));
        Bukkit.getScheduler().runTaskLater(WildPowers.get(), fb::remove, 40L);
    }

    /** Ground pops up: the top block becomes air (or `rep`) for a while and a chunk of it flies off. */
    public static void breakGround(Player p, Location at, Material rep, boolean withDebris) {
        Block t = top(at); if (t == null) return;
        BlockData od = t.getBlockData();
        if (change(p, t, rep == null ? Material.AIR : rep, true) && withDebris) debris(t.getLocation().add(.5, 1, .5), od);
    }

    public static void crater(Player p, Location c, double r, int depth, Material floor) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
            double d = Math.hypot(dx, dz); if (d > r) continue;
            Block t = top(c.clone().add(dx, 0, dz)); if (t == null) continue;
            BlockData od = t.getBlockData();
            int layers = d < r * 0.5 ? depth : 1;
            for (int i = 0; i < layers; i++) change(p, t.getRelative(0, -i, 0), Material.AIR, true);
            if (floor != null) change(p, t.getRelative(0, -layers, 0), floor, true);
            if (chance(7)) debris(t.getLocation().add(.5, 1, .5), od);
        }
    }

    public static void scorch(Player p, Location c, double r, Material mat) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) for (int dz = -ri; dz <= ri; dz++) {
            if (Math.hypot(dx, dz) > r) continue;
            Block t = top(c.clone().add(dx, 0, dz)); if (t != null) change(p, t, mat, true);
        }
    }

    /** Real (temporary) fire block on bare natural ground; skipped if anything flammable is nearby so it can't spread. */
    public static void fireAt(Player p, Location l) {
        Block t = top(l); if (t == null || !NATURAL.contains(t.getType())) return;
        Block above = t.getRelative(BlockFace.UP);
        if (!above.getType().isAir()) return;
        for (int dx = -3; dx <= 3; dx++) for (int dy = -1; dy <= 5; dy++) for (int dz = -3; dz <= 3; dz++)
            if (t.getRelative(dx, dy, dz).getType().isBurnable()) return;
        change(p, above, Material.FIRE, false);
    }

    public static void scorchAt(Player p, Location l, Material mat) { Block t = top(l); if (t != null) change(p, t, mat, true); }

    public static void sphere(Player p, Location c, double r) {
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) for (int dy = -ri; dy <= ri; dy++) for (int dz = -ri; dz <= ri; dz++) {
            if (dx * dx + dy * dy + dz * dz > r * r) continue;
            Block b = c.getWorld().getBlockAt(c.getBlockX() + dx, c.getBlockY() + dy, c.getBlockZ() + dz);
            BlockData od = b.getBlockData();
            if (change(p, b, Material.AIR, true) && chance(10)) debris(b.getLocation().add(.5, .5, .5), od);
        }
    }

    public static void plant(Player p, Location l, Material flower) {
        Block t = top(l); if (t == null) return;
        Material m = t.getType();
        if (m == Material.GRASS_BLOCK || m == Material.MOSS_BLOCK || m == Material.DIRT || m == Material.PODZOL) change(p, t.getRelative(BlockFace.UP), flower, false);
    }

    /** Visual only: flying copies of nearby ground blocks (no terrain change). */
    public static void debrisBurst(Location c, int n) {
        for (int i = 0; i < n; i++) {
            Block t = top(c.clone().add((Math.random() - .5) * 5, 0, (Math.random() - .5) * 5));
            if (t != null) debris(t.getLocation().add(.5, 1, .5), t.getBlockData());
        }
    }
}
