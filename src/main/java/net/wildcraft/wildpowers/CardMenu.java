package net.wildcraft.wildpowers;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.Component;
import java.util.*;

import static net.wildcraft.wildpowers.PowerManager.mm;

/** Power card selection menu. Click a card to claim that power (only while you have none). */
public final class CardMenu implements InventoryHolder {
    private static final int[] SLOTS = {9, 10, 11, 12, 13, 14, 15, 16};
    private final Map<Integer, Power> cards = new HashMap<>();
    private Inventory inv;

    public Power at(int slot) { return cards.get(slot); }
    @Override public Inventory getInventory() { return inv; }

    private static Material icon(String id) {
        return switch (id) {
            case "thunder" -> Material.LIGHTNING_ROD;
            case "shadow" -> Material.BLACK_DYE;
            case "nature" -> Material.OAK_SAPLING;
            case "fire" -> Material.BLAZE_POWDER;
            case "earth" -> Material.GRASS_BLOCK;
            case "wind" -> Material.FEATHER;
            case "ocean" -> Material.HEART_OF_THE_SEA;
            default -> Material.ENDER_EYE;
        };
    }

    public static void open(PowerManager pm, Player p) {
        CardMenu h = new CardMenu();
        h.inv = Bukkit.createInventory(h, 27, mm("<dark_gray><bold>Choose Your Power"));
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta pm0 = pane.getItemMeta(); pm0.displayName(Component.empty()); pane.setItemMeta(pm0);
        for (int i = 0; i < 27; i++) h.inv.setItem(i, pane);
        int i = 0;
        for (Power pw : pm.all()) {
            if (i >= SLOTS.length) break;
            ItemStack it = new ItemStack(icon(pw.id));
            ItemMeta m = it.getItemMeta();
            m.displayName(mm("<!italic><" + pw.tag + "><bold>" + pw.name + " Card"));
            List<Component> lore = new ArrayList<>();
            for (Ability a : pw.abilities()) lore.add(mm("<!italic><gray>• <white>" + a.name + " <dark_gray>(" + (int) a.cooldown() + "s)"));
            lore.add(Component.empty());
            lore.add(mm("<!italic><" + pw.tag + ">Click to choose this power"));
            m.lore(lore);
            it.setItemMeta(m);
            h.inv.setItem(SLOTS[i], it);
            h.cards.put(SLOTS[i], pw);
            i++;
        }
        p.openInventory(h.inv);
    }
}
