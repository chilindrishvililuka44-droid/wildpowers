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
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.ArmorStand;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Sound;
import org.bukkit.Bukkit;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.Location;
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
        pm.toggleMode(p);
    }

    @EventHandler
    public void onUseCrystal(PlayerInteractEvent e) {
        if (CardStage.active(e.getPlayer())) return;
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
            CardStage.open(pm, rp);
            return;
        }
        Power pw = pm.readItem(it);
        if (pw == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (pw.id.equals("admin") && !p.hasPermission("wildpowers.admin")) { p.sendActionBar(PowerManager.mm("<red>Only admins can bind this power.")); return; }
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
        Bukkit.getScheduler().runTaskLater(WildPowers.get(), () -> { if (p.isOnline() && pm.getPower(p) == null) CardStage.open(pm, p); }, 30L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCardPick(PlayerInteractEvent e) {
        if (e.getAction() == Action.PHYSICAL || e.getHand() != EquipmentSlot.HAND) return;
        CardStage st = CardStage.get(e.getPlayer());
        if (st == null) return;
        e.setCancelled(true);
        st.click();
    }

    @EventHandler
    public void onCardSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && CardStage.active(e.getPlayer())) {
            CardStage.close(e.getPlayer());
            e.getPlayer().sendMessage(PowerManager.mm("<gray>Card screen closed. Use /wp cards to reopen."));
        }
    }

    @EventHandler
    public void onCardMove(PlayerMoveEvent e) {
        if (!CardStage.active(e.getPlayer()) || e.getTo() == null) return;
        Location f = e.getFrom(), t = e.getTo();
        if (f.getX() == t.getX() && f.getZ() == t.getZ()) return;
        Location n = f.clone(); n.setYaw(t.getYaw()); n.setPitch(t.getPitch()); n.setY(t.getY());
        e.setTo(n);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onCardDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && CardStage.active(p)) e.setCancelled(true);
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

    /** Power mode: hotbar keys 1-4 cast abilities 1-4; the held slot never changes. */
    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        if (!pm.inMode(p)) return;
        int ns = e.getNewSlot();
        e.setCancelled(true);
        if (ns < 4) pm.cast(p, ns);
    }

    @EventHandler
    public void onDebrisLand(EntityChangeBlockEvent e) {
        if (BlockFx.isDebris(e.getEntity())) { e.setCancelled(true); e.getEntity().remove(); }
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        LivingEntity v = e.getEntity();
        Player k = v.getKiller();
        if (k == null || v instanceof ArmorStand || pm.getPower(k) == null) return;
        var cfg = WildPowers.get().getConfig();
        pm.levels().addXp(k, v instanceof Player ? cfg.getInt("leveling.kill-player-xp", 40) : cfg.getInt("leveling.kill-mob-xp", 8));
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { Player p = e.getPlayer(); pm.exitMode(p); ShadowPower.breakCloak(p); EarthPower.clearShield(p); CardStage.close(p); pm.sidebar().remove(p); pm.forget(p); }
    @EventHandler public void onDeath(PlayerDeathEvent e) { Player p = e.getPlayer(); pm.exitMode(p); ShadowPower.breakCloak(p); EarthPower.clearShield(p); }
}
