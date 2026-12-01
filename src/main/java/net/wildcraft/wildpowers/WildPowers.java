package net.wildcraft.wildpowers;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class WildPowers extends JavaPlugin {
    private static WildPowers inst;
    private PowerManager manager;

    public static WildPowers get() { return inst; }
    public PowerManager powers() { return manager; }

    @Override public void onEnable() {
        inst = this;
        saveDefaultConfig();
        manager = new PowerManager(this);
        manager.start();
        BlockFx.start(this);
        getServer().getPluginManager().registerEvents(new PowerListener(manager), this);
        PowerCommand cmd = new PowerCommand(manager);
        getCommand("wildpowers").setExecutor(cmd);
        getCommand("wildpowers").setTabCompleter(cmd);
    }

    @Override public void onDisable() {
        BlockFx.restoreAll();
        for (Player p : Bukkit.getOnlinePlayers()) { ShadowPower.breakCloak(p); EarthPower.clearShield(p); CardStage.close(p); manager.exitMode(p); manager.sidebar().restore(p); }
    }
}
