package net.wildcraft.wildpowers;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Sound;
import org.bukkit.Bukkit;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

public final class PowerListener implements Listener {
    private final PowerManager pm;
    public PowerListener(PowerManager pm) { this.pm = pm; }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!WildPowers.get().getConfig().getBoolean("global.hotkey-enabled", true)) return;
        if (pm.getPower(p) == null) return;
        e.setCancelled(true);
        if (p.isSneaking()) pm.cycle(p); else pm.cast(p, pm.selected(p));
    }

    @EventHandler
    public void onUseCrystal(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (pm.isResetItem(it)) {
            e.setCancelled(true);
            Player rp = e.getPlayer();
            if (pm.getPower(rp) == null) { rp.sendActionBar(PowerManager.mm("<gray>You have no power to remove.")); return; }
            it.setAmount(it.getAmount() - 1);
            ShadowPower.breakCloak(rp); EarthPower.clearShield(rp);
            pm.setPower(rp, null);
            rp.sendMessage(PowerManager.mm("<red>Your power was erased. Choose a new card!"));
            rp.playSound(rp.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.2f);
            CardMenu.open(pm, rp);
            return;
        }
        Power pw = pm.readItem(it);
        if (pw == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (pm.getPower(p) == pw) { p.sendActionBar(PowerManager.mm("<gray>You already wield " + pw.name + ".")); return; }
        it.setAmount(it.getAmount() - 1);
        ShadowPower.breakCloak(p); EarthPower.clearShield(p);
        pm.setPower(p, pw);
        p.sendMessage(PowerManager.mm("<" + pw.tag + ">You now wield <bold>" + pw.name + "</bold>!"));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        pw.activation(p);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if (!WildPowers.get().getConfig().getBoolean("global.card-menu-on-join", true)) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(WildPowers.get(), () -> { if (p.isOnline() && pm.getPower(p) == null) CardMenu.open(pm, p); }, 30L);
    }

    @EventHandler
    public void onCardClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof CardMenu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        Power pw = menu.at(e.getSlot());
        if (pw == null) return;
        if (pm.getPower(p) != null) { p.closeInventory(); return; }
        pm.setPower(p, pw);
        p.closeInventory();
        p.sendMessage(PowerManager.mm("<" + pw.tag + ">You chose <bold>" + pw.name + "</bold>! F = cast, Shift+F = switch ability."));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        pw.activation(p);
    }

    @EventHandler
    public void onCardDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof CardMenu) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (Combat.checking()) return;
        if (e.getEntity() instanceof Player p) EarthPower.absorb(p, e);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDealt(EntityDamageByEntityEvent e) {
        if (Combat.checking()) return;
        Entity d = e.getDamager();
        Player p = d instanceof Player pl ? pl : (d instanceof Projectile pr && pr.getShooter() instanceof Player s ? s : null);
        if (p != null) ShadowPower.breakCloak(p);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { ShadowPower.breakCloak(e.getPlayer()); EarthPower.clearShield(e.getPlayer()); pm.forget(e.getPlayer()); }
    @EventHandler public void onDeath(PlayerDeathEvent e) { ShadowPower.breakCloak(e.getPlayer()); EarthPower.clearShield(e.getPlayer()); }
}
