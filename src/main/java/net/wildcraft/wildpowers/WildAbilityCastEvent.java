package net.wildcraft.wildpowers;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Fired before any ability is cast. Cancel it from a combat/region plugin to restrict abilities. */
public final class WildAbilityCastEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player; private final Power power; private final Ability ability; private boolean cancelled;
    public WildAbilityCastEvent(Player p, Power power, Ability a) { this.player = p; this.power = power; this.ability = a; }
    public Player getPlayer() { return player; }
    public Power getPower() { return power; }
    public Ability getAbility() { return ability; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean c) { cancelled = c; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
