package net.wildcraft.wildpowers;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import java.util.*;

import static net.wildcraft.wildpowers.PowerManager.mm;

/** Right-hand sidebar: power, level, XP bar and ability keys with cooldowns. Uses a per-player scoreboard. */
public final class Sidebar {
    private final WildPowers plugin;
    private final PowerManager pm;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Map<UUID, Integer> lineCount = new HashMap<>();

    public Sidebar(WildPowers plugin, PowerManager pm) { this.plugin = plugin; this.pm = pm; }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { for (Player p : Bukkit.getOnlinePlayers()) update(p); }, 20L, 10L);
    }

    public void remove(Player p) {
        boards.remove(p.getUniqueId()); lineCount.remove(p.getUniqueId());
    }

    public void restore(Player p) {
        if (boards.remove(p.getUniqueId()) != null) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        lineCount.remove(p.getUniqueId());
    }

    public void update(Player p) {
        if (!plugin.getConfig().getBoolean("leveling.sidebar", true)) { restore(p); return; }
        UUID id = p.getUniqueId();
        Scoreboard sb = boards.get(id);
        if (sb == null) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective o = sb.registerNewObjective("wp", Criteria.DUMMY, mm("<gold><bold>WILDPOWERS"));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            boards.put(id, sb);
        }
        if (p.getScoreboard() != sb) p.setScoreboard(sb);
        Objective o = sb.getObjective("wp");
        if (o == null) return;
        List<Component> lines = build(p);
        int old = lineCount.getOrDefault(id, 0);
        for (int i = 0; i < lines.size(); i++) {
            Score s = o.getScore("l" + i);
            s.setScore(lines.size() - i);
            s.customName(lines.get(i));
            s.numberFormat(NumberFormat.blank());
        }
        for (int i = lines.size(); i < old; i++) sb.resetScores("l" + i);
        lineCount.put(id, lines.size());
    }

    private List<Component> build(Player p) {
        List<Component> L = new ArrayList<>();
        Power pw = pm.getPower(p);
        LevelManager lm = pm.levels();
        if (pw == null) {
            L.add(mm(" ")); L.add(mm("<gray>No power chosen")); L.add(mm("<dark_gray>Use /wp cards"));
            return L;
        }
        int lv = lm.level(p), max = lm.maxLevel();
        L.add(mm(" "));
        L.add(mm("<" + pw.tag + "><bold>" + pw.name.toUpperCase()));
        if (lm.enabled()) {
            L.add(mm("<gray>Level <white>" + lv + (lv >= max ? " <gold>MAX" : "<dark_gray>/" + max)));
            if (lv < max) {
                int xp = lm.xp(p), need = lm.need(lv), filled = Math.min(10, (int) Math.floor(10.0 * xp / need));
                L.add(mm("<" + pw.tag + ">" + "█".repeat(filled) + "<dark_gray>" + "█".repeat(10 - filled)));
                L.add(mm("<gray>XP <white>" + xp + "<dark_gray>/" + need));
            }
        }
        L.add(mm(" "));
        List<Ability> abs = pw.abilities();
        for (int i = 0; i < abs.size(); i++) {
            Ability a = abs.get(i);
            String key = "<dark_gray>[<white>" + (i + 1) + "<dark_gray>] ";
            int unlock = lm.unlockLevel(pw, i);
            if (lm.enabled() && lv < unlock) { L.add(mm(key + "<red>Locked <dark_gray>Lv " + unlock)); continue; }
            double rem = pm.remaining(p, pw, a);
            L.add(mm(key + (rem <= 0.05 ? "<green>" + a.name : "<gray>" + a.name + " <red>" + String.format("%.1f", rem) + "s")));
        }
        L.add(mm(" "));
        L.add(mm("<dark_gray>F <gray>power mode " + (pm.inMode(p) ? "<green>ON" : "<red>OFF")));
        return L;
    }
}
