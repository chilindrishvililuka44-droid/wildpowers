package net.wildcraft.wildpowers;

import org.bukkit.entity.Player;

public abstract class Ability {
    public final Power power; public final String id, name;
    protected final WildPowers plugin = WildPowers.get();
    protected Ability(Power power, String id, String name) { this.power = power; this.id = id; this.name = name; }
    public String path() { return "powers." + power.id + ".abilities." + id + "."; }
    public double num(String key, double def) { return plugin.getConfig().getDouble(path() + key, def); }
    public boolean flag(String key, boolean def) { return plugin.getConfig().getBoolean(path() + key, def); }
    public boolean enabled() { return plugin.getConfig().getBoolean(path() + "enabled", true); }
    public double cooldown() { return num("cooldown", 10); }
    public String message() { return plugin.getConfig().getString(path() + "message", "<" + power.tag + "><bold>" + name + "!</bold>"); }
    /** Perform the ability. Return false (and tell the player why) if it could not be used; no cooldown is consumed then. */
    public abstract boolean cast(Player p);
    protected boolean fail(Player p, String why) { p.sendActionBar(PowerManager.mm("<red>" + why)); return false; }
}
