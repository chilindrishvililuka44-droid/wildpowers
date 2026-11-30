package net.wildcraft.wildpowers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;

public final class PowerManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final WildPowers plugin;
    private final NamespacedKey key, itemKey;
    private final Map<String, Power> powers = new LinkedHashMap<>();
    private final Map<UUID, Integer> selected = new HashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();
    private final Set<UUID> mode = new HashSet<>();
    private final Map<UUID, Integer> prevSlot = new HashMap<>();
    private final LevelManager levels;
    private final Sidebar sidebar;
    private int tick = 0;

    public PowerManager(WildPowers plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "power");
        this.itemKey = new NamespacedKey(plugin, "power_item");
        this.levels = new LevelManager(plugin);
        this.sidebar = new Sidebar(plugin, this);
        for (Power p : List.of(new ThunderPower(), new ShadowPower(), new NaturePower(), new FirePower(),
                new EarthPower(), new WindPower(), new OceanPower(), new VoidPower(), new AdminPower())) powers.put(p.id, p);
    }

    public void start() {
        sidebar.start();
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            tick++;
            for (UUID id : new ArrayList<>(mode)) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !p.isOnline()) { mode.remove(id); prevSlot.remove(id); continue; }
                Power pw = getPower(p);
                if (pw == null) { exitMode(p); continue; }
                pw.ambient(p, tick, levels.level(p));
            }
        }, 4L, 2L);
    }

    public static Component mm(String s) { return MM.deserialize(s); }
    public LevelManager levels() { return levels; }
    public Sidebar sidebar() { return sidebar; }
    public Collection<Power> all() { return powers.values(); }
    public Power get(String id) { return id == null ? null : powers.get(id.toLowerCase(Locale.ROOT)); }

    public Power getPower(Player p) {
        String id = p.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return id == null ? null : powers.get(id);
    }

    public void setPower(Player p, Power pw) {
        exitMode(p);
        if (pw == null) p.getPersistentDataContainer().remove(key);
        else p.getPersistentDataContainer().set(key, PersistentDataType.STRING, pw.id);
        selected.put(p.getUniqueId(), 0);
    }

    public int selected(Player p) { return selected.getOrDefault(p.getUniqueId(), 0); }

    public void select(Player p, int i) {
        Power pw = getPower(p); if (pw == null) return;
        if (i < 0 || i >= pw.abilities().size()) return;
        selected.put(p.getUniqueId(), i);
    }

    public void forget(Player p) { selected.remove(p.getUniqueId()); }

    // ---- power mode: F toggles; while on, hotbar keys 1-4 cast abilities 1-4 ----
    public boolean inMode(Player p) { return mode.contains(p.getUniqueId()); }

    public void toggleMode(Player p) {
        if (inMode(p)) {
            exitMode(p);
            p.sendActionBar(mm("<red>Power mode OFF"));
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.6f, 1.4f);
            return;
        }
        Power pw = getPower(p);
        if (pw == null) { p.sendMessage(mm("<red>You don't have a power yet. Use /wp cards.")); return; }
        mode.add(p.getUniqueId());
        prevSlot.put(p.getUniqueId(), p.getInventory().getHeldItemSlot());
        p.getInventory().setHeldItemSlot(8);
        p.sendActionBar(mm("<" + pw.tag + "><bold>POWER MODE ON</bold> <gray>- press <white>1-4</white> to cast, <white>F</white> to exit"));
        Fx.modeEnter(p, pw.color());
    }

    public void exitMode(Player p) {
        if (mode.remove(p.getUniqueId())) {
            Integer s = prevSlot.remove(p.getUniqueId());
            if (s != null && p.isOnline()) p.getInventory().setHeldItemSlot(s);
        }
    }

    public double remaining(Player p, Power pw, Ability a) {
        Map<String, Long> m = cooldowns.get(p.getUniqueId());
        if (m == null) return 0;
        Long u = m.get(pw.id + ":" + a.id);
        return u == null ? 0 : Math.max(0, (u - System.currentTimeMillis()) / 1000.0);
    }

    /** One-use Power Crystal: right-click to bind that power. */
    public ItemStack createItem(Power pw, int amount) {
        ItemStack it = new ItemStack(Material.NETHER_STAR, amount);
        ItemMeta m = it.getItemMeta();
        m.displayName(mm("<!italic><" + pw.tag + "><bold>" + pw.name + " Power Crystal"));
        m.lore(List.of(mm("<!italic><gray>Right-click to bind this power."), mm("<!italic><dark_gray>Replaces your current power.")));
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, pw.id);
        it.setItemMeta(m);
        return it;
    }

    /** One-use Power Eraser: removes your power and reopens the card screen. */
    public ItemStack createResetItem(int amount) {
        ItemStack it = new ItemStack(Material.ECHO_SHARD, amount);
        ItemMeta m = it.getItemMeta();
        m.displayName(mm("<!italic><red><bold>Power Eraser"));
        m.lore(List.of(mm("<!italic><gray>Right-click to remove your power"), mm("<!italic><gray>and choose a new card.")));
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, "reset");
        it.setItemMeta(m);
        return it;
    }

    public boolean isResetItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return false;
        return "reset".equals(it.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING));
    }

    public Power readItem(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return get(it.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING));
    }

    private String restriction(Player p) {
        if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return "You can't use powers right now.";
        var cfg = plugin.getConfig();
        if (cfg.getStringList("global.blocked-worlds").contains(p.getWorld().getName())) return "Powers are disabled in this world.";
        if (cfg.getBoolean("global.require-pvp-enabled", true) && !p.getWorld().getPVP()) return "Powers are disabled here (PvP is off).";
        return null;
    }

    public void cast(Player p, int idx) {
        Power pw = getPower(p);
        if (pw == null) { p.sendMessage(mm("<red>You don't have a power yet. Use /wp cards.")); return; }
        if (!p.hasPermission("wildpowers.use")) return;
        if (pw.id.equals("admin") && !p.hasPermission("wildpowers.admin")) { p.sendActionBar(mm("<red>The Admin power is for admins only.")); return; }
        List<Ability> list = pw.abilities();
        if (idx < 0 || idx >= list.size()) return;
        Ability a = list.get(idx);
        if (!a.enabled()) { p.sendActionBar(mm("<red>That ability is disabled.")); return; }
        int need = levels.unlockLevel(pw, idx);
        if (levels.enabled() && levels.level(p) < need) { p.sendActionBar(mm("<red>" + a.name + " unlocks at level " + need)); return; }
        String r = restriction(p);
        if (r != null) { p.sendActionBar(mm("<red>" + r)); return; }
        WildAbilityCastEvent ev = new WildAbilityCastEvent(p, pw, a);
        plugin.getServer().getPluginManager().callEvent(ev);
        if (ev.isCancelled()) { p.sendActionBar(mm("<red>You can't use abilities right now.")); return; }
        long now = System.currentTimeMillis();
        String ck = pw.id + ":" + a.id;
        Map<String, Long> cds = cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        Long until = cds.get(ck);
        if (until != null && until > now) {
            p.sendActionBar(mm("<gray>" + a.name + " <red>cooldown: <white>" + String.format("%.1f", (until - now) / 1000.0) + "s"));
            return;
        }
        boolean ok;
        try { ok = a.cast(p); }
        catch (Throwable t) { plugin.getLogger().warning("Ability " + ck + " failed: " + t); ok = false; }
        if (!ok) return;
        cds.put(ck, now + (long) (a.cooldown() * levels.cooldownMultiplier(p) * 1000));
        pw.activation(p);
        Fx.sigil(p.getLocation().add(0, 0.1, 0), pw.color(), Color.WHITE, 8);
        p.sendActionBar(mm(a.message()));
        levels.addXp(p, plugin.getConfig().getInt("leveling.cast-xp", 4));
    }
}
