package net.wildcraft.wildpowers;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.stream.Collectors;

import static net.wildcraft.wildpowers.PowerManager.mm;

public final class PowerCommand implements CommandExecutor, TabCompleter {
    private final PowerManager pm;
    public PowerCommand(PowerManager pm) { this.pm = pm; }

    @Override public boolean onCommand(CommandSender s, Command c, String l, String[] a) {
        String sub = a.length == 0 ? "info" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> s.sendMessage(mm("<gray>Powers: " + pm.all().stream().map(p -> "<" + p.tag + ">" + p.name).collect(Collectors.joining("<gray>, "))));
            case "info" -> {
                if (!(s instanceof Player p)) return true;
                Power pw = pm.getPower(p);
                if (pw == null) { p.sendMessage(mm("<red>You have no power. Use /wp cards to choose one.")); return true; }
                p.sendMessage(mm("<" + pw.tag + "><bold>" + pw.name + "</bold> <gray>(F = power mode, then 1-4 to cast)"));
                int i = 1; for (Ability ab : pw.abilities()) p.sendMessage(mm("<gray>" + (i++) + ". <white>" + ab.name + " <dark_gray>- cooldown " + (int) ab.cooldown() + "s"));
            }
            case "cards" -> {
                if (!(s instanceof Player p)) return true;
                if (pm.getPower(p) != null) { p.sendMessage(mm("<red>You already have a power. Use a Power Eraser to reset it.")); return true; }
                CardStage.open(pm, p);
            }
            case "give" -> {
                if (!s.hasPermission("wildpowers.admin")) { s.sendMessage(mm("<red>No permission.")); return true; }
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                boolean reset = a.length > 2 && a[2].equalsIgnoreCase("reset");
                Power pw = a.length > 2 ? pm.get(a[2]) : null;
                if (t != null && reset) {
                    int n = 1; try { if (a.length > 3) n = Math.max(1, Math.min(64, Integer.parseInt(a[3]))); } catch (NumberFormatException ex) { }
                    t.getInventory().addItem(pm.createResetItem(n)).values().forEach(i -> t.getWorld().dropItemNaturally(t.getLocation(), i));
                    s.sendMessage(mm("<green>Gave " + t.getName() + " " + n + "x Power Eraser."));
                    return true;
                }
                if (t == null || pw == null) { s.sendMessage(mm("<red>Usage: /wp give <player> <power|reset> [amount]")); return true; }
                int amt = 1; try { if (a.length > 3) amt = Math.max(1, Math.min(64, Integer.parseInt(a[3]))); } catch (NumberFormatException ex) { }
                t.getInventory().addItem(pm.createItem(pw, amt)).values().forEach(i -> t.getWorld().dropItemNaturally(t.getLocation(), i));
                s.sendMessage(mm("<green>Gave " + t.getName() + " " + amt + "x " + pw.name + " Power Crystal."));
            }
            case "set" -> {
                if (!s.hasPermission("wildpowers.admin")) { s.sendMessage(mm("<red>No permission.")); return true; }
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null || a.length < 3) { s.sendMessage(mm("<red>Usage: /wp set <player> <power|none>")); return true; }
                Power pw = pm.get(a[2]);
                if (pw == null && !a[2].equalsIgnoreCase("none")) { s.sendMessage(mm("<red>Unknown power.")); return true; }
                pm.setPower(t, pw);
                s.sendMessage(mm("<green>Set " + t.getName() + " to " + (pw == null ? "none" : pw.name)));
                t.sendMessage(mm(pw == null ? "<gray>Your power was removed." : "<" + pw.tag + ">You now wield " + pw.name + "!"));
            }
            case "debug" -> {
                if (!s.hasPermission("wildpowers.admin")) { s.sendMessage(mm("<red>No permission.")); return true; }
                boolean on = !WildPowers.get().getConfig().getBoolean("global.debug", false);
                WildPowers.get().getConfig().set("global.debug", on);
                s.sendMessage(mm("<green>Debug " + (on ? "ON" : "OFF") + ". Hits that fail will explain why in your action bar and the console."));
            }
            case "level", "xp" -> {
                if (!s.hasPermission("wildpowers.admin")) { s.sendMessage(mm("<red>No permission.")); return true; }
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null; int n;
                try { n = Integer.parseInt(a[2]); } catch (Exception ex) { s.sendMessage(mm("<red>Usage: /wp " + sub + " <player> <number>")); return true; }
                if (t == null) { s.sendMessage(mm("<red>Player not found.")); return true; }
                if (sub.equals("level")) pm.levels().set(t, n, 0); else pm.levels().addXp(t, n);
                s.sendMessage(mm("<green>Done. " + t.getName() + " is now level " + pm.levels().level(t) + "."));
            }
            case "cast", "select" -> {
                if (!(s instanceof Player p)) return true;
                int i; try { i = Integer.parseInt(a[1]) - 1; } catch (Exception ex) { s.sendMessage(mm("<red>Usage: /wp " + sub + " <1-4>")); return true; }
                if (sub.equals("cast")) pm.cast(p, i); else pm.select(p, i);
            }
            case "reload" -> {
                if (!s.hasPermission("wildpowers.admin")) { s.sendMessage(mm("<red>No permission.")); return true; }
                WildPowers.get().reloadConfig(); s.sendMessage(mm("<green>WildPowers config reloaded."));
            }
            default -> s.sendMessage(mm("<red>Usage: /wp <list|info|cards|give|set|level|xp|cast|reload>"));
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) out.addAll(List.of("list", "info", "cards", "give", "set", "level", "xp", "debug", "cast", "reload"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("give")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        else if (a.length == 3 && a[0].equalsIgnoreCase("give")) { pm.all().forEach(p -> out.add(p.id)); out.add("reset"); }
        else if (a.length == 2 && (a[0].equalsIgnoreCase("set") || a[0].equalsIgnoreCase("level") || a[0].equalsIgnoreCase("xp"))) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        else if (a.length == 3 && a[0].equalsIgnoreCase("set")) { pm.all().forEach(p -> out.add(p.id)); out.add("none"); }
        else if (a.length == 2 && (a[0].equalsIgnoreCase("cast") || a[0].equalsIgnoreCase("select"))) out.addAll(List.of("1", "2", "3", "4"));
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
