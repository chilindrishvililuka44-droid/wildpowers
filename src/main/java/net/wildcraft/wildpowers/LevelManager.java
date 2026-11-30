package net.wildcraft.wildpowers;

import net.kyori.adventure.title.Title;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import java.time.Duration;
import java.util.*;

import static net.wildcraft.wildpowers.PowerManager.mm;

/** Player level + XP, stored on the player (persists across restarts). Higher level = more damage, shorter cooldowns, unlocks. */
public final class LevelManager {
    private final WildPowers plugin;
    private final NamespacedKey lvKey, xpKey;
    private final Map<UUID, Long> lastHit = new HashMap<>();

    public LevelManager(WildPowers plugin) {
        this.plugin = plugin;
        this.lvKey = new NamespacedKey(plugin, "wp_level");
        this.xpKey = new NamespacedKey(plugin, "wp_xp");
    }

    private FileConfiguration c() { return plugin.getConfig(); }
    public boolean enabled() { return c().getBoolean("leveling.enabled", true); }
    public int maxLevel() { return Math.max(1, c().getInt("leveling.max-level", 30)); }

    public int level(Player p) {
        Integer v = p.getPersistentDataContainer().get(lvKey, PersistentDataType.INTEGER);
        return v == null ? 1 : Math.min(v, maxLevel());
    }
    public int xp(Player p) {
        Integer v = p.getPersistentDataContainer().get(xpKey, PersistentDataType.INTEGER);
        return v == null ? 0 : v;
    }
    public int need(int level) {
        return (int) Math.round(c().getDouble("leveling.base-xp", 100) * Math.pow(c().getDouble("leveling.xp-growth", 1.12), level - 1));
    }
    public void set(Player p, int level, int xp) {
        p.getPersistentDataContainer().set(lvKey, PersistentDataType.INTEGER, Math.max(1, Math.min(level, maxLevel())));
        p.getPersistentDataContainer().set(xpKey, PersistentDataType.INTEGER, Math.max(0, xp));
    }

    public double damageMultiplier(Player p) {
        if (!enabled()) return 1.0;
        return 1.0 + (level(p) - 1) * c().getDouble("leveling.damage-per-level", 0.03);
    }
    public double cooldownMultiplier(Player p) {
        if (!enabled()) return 1.0;
        return 1.0 - Math.min(c().getDouble("leveling.max-cooldown-reduction", 0.3), (level(p) - 1) * c().getDouble("leveling.cooldown-reduction-per-level", 0.01));
    }
    public int unlockLevel(Power pw, int idx) {
        if (!enabled() || pw.id.equals("admin")) return 1;
        List<Integer> l = c().getIntegerList("leveling.unlock-levels");
        return idx < l.size() ? Math.max(1, l.get(idx)) : 1;
    }

    public void addXp(Player p, int amount) {
        if (!enabled() || amount <= 0) return;
        int lv = level(p), xp = xp(p) + amount, max = maxLevel(), start = lv;
        while (lv < max && xp >= need(lv)) { xp -= need(lv); lv++; }
        if (lv >= max) xp = 0;
        set(p, lv, xp);
        if (lv > start) levelUp(p, start, lv);
    }

    public void hitXp(Player p, LivingEntity t) {
        long now = System.currentTimeMillis();
        Long last = lastHit.get(p.getUniqueId());
        if (last != null && now - last < 1000) return;
        lastHit.put(p.getUniqueId(), now);
        addXp(p, t instanceof Player ? c().getInt("leveling.player-hit-xp", 6) : c().getInt("leveling.hit-xp", 3));
    }

    private void levelUp(Player p, int from, int to) {
        Power pw = WildPowers.get().powers().getPower(p);
        StringBuilder unlocked = new StringBuilder();
        if (pw != null) for (int i = 0; i < pw.abilities().size(); i++) {
            int u = unlockLevel(pw, i);
            if (u > from && u <= to) unlocked.append(unlocked.length() > 0 ? ", " : "").append(pw.abilities().get(i).name);
        }
        String sub = "<gray>Level <white>" + to + (unlocked.length() > 0 ? " <dark_gray>| <green>Unlocked: " + unlocked : "");
        p.showTitle(Title.title(mm("<gold><bold>LEVEL UP!"), mm(sub),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2000), Duration.ofMillis(600))));
        Fx.levelUp(p);
    }
}
