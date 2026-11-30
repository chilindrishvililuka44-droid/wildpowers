package net.wildcraft.wildpowers;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import java.util.*;

import static net.wildcraft.wildpowers.PowerManager.mm;

/**
 * Floating power cards: custom text-display panels in front of the player (visible only to them).
 * Look at a card (it lights up and grows) and click to choose. Shift closes the screen.
 */
public final class CardStage {
    private static final Map<UUID, CardStage> ACTIVE = new HashMap<>();
    private static final Map<String, String> SUB = Map.of(
            "thunder", "Master of Lightning", "shadow", "Master of Darkness", "nature", "Master of Life",
            "fire", "Master of Flames", "earth", "Master of the Ground", "wind", "Master of the Sky",
            "ocean", "Master of Water", "void", "Master of Space", "admin", "Overlord - Admins only");

    private static final class Card {
        Power power; TextDisplay display; Location center; int[] rgb; float scale;
    }

    private final PowerManager pm;
    private final Player player;
    private final List<Card> cards = new ArrayList<>();
    private final Location origin;
    private BukkitRunnable task;
    private int hovered = -1;

    private CardStage(PowerManager pm, Player p) { this.pm = pm; this.player = p; this.origin = p.getLocation(); }

    public static boolean active(Player p) { return ACTIVE.containsKey(p.getUniqueId()); }
    public static CardStage get(Player p) { return ACTIVE.get(p.getUniqueId()); }

    public static void close(Player p) {
        CardStage s = ACTIVE.remove(p.getUniqueId());
        if (s != null) s.teardown();
    }

    public static void open(PowerManager pm, Player p) {
        close(p);
        if (pm.getPower(p) != null || !p.isOnline()) return;
        CardStage s = new CardStage(pm, p);
        ACTIVE.put(p.getUniqueId(), s);
        s.start();
    }

    private Color argb(int a, int[] rgb, double k) {
        return Color.fromARGB(a, (int) Math.min(255, rgb[0] * k), (int) Math.min(255, rgb[1] * k), (int) Math.min(255, rgb[2] * k));
    }

    private void apply(Card c, boolean hover) {
        c.display.setBackgroundColor(hover ? argb(235, c.rgb, 0.65) : argb(200, c.rgb, 0.22));
        float s = c.scale * (hover ? 1.15f : 1f);
        c.display.setInterpolationDelay(0);
        c.display.setInterpolationDuration(4);
        c.display.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(s, s, s), new AxisAngle4f()));
    }

    private void start() {
        var cfg = WildPowers.get().getConfig();
        float scale = (float) cfg.getDouble("global.card-scale", 0.5);
        double spacing = cfg.getDouble("global.card-spacing", 1.35);
        Location eye = player.getEyeLocation();
        Vector f = eye.getDirection().setY(0);
        if (f.lengthSquared() < 1e-4) f = new Vector(0, 0, 1);
        f.normalize();
        Vector right = new Vector(-f.getZ(), 0, f.getX());
        List<Power> list = new ArrayList<>();
        for (Power pw0 : pm.all()) if (!pw0.id.equals("admin") || player.hasPermission("wildpowers.admin")) list.add(pw0);
        int n = list.size(), cols = n > 8 ? 3 : 4, rows = (n + cols - 1) / cols;
        for (int i = 0; i < n; i++) {
            Power pw = list.get(i);
            int col = i % cols, row = i / cols;
            double cx = col - (cols - 1) / 2.0, cy = (rows - 1) / 2.0 - row;
            Location c = eye.clone().add(f.clone().multiply(3.2 + Math.abs(cx) * 0.2))
                    .add(right.clone().multiply(cx * spacing)).add(0, cy * 1.5, 0);
            int v = Integer.parseInt(pw.tag.substring(1), 16);
            Card card = new Card();
            card.power = pw; card.center = c; card.scale = scale;
            card.rgb = new int[]{(v >> 16) & 255, (v >> 8) & 255, v & 255};
            StringBuilder sb = new StringBuilder();
            sb.append("<").append(pw.tag).append("><bold>").append(pw.name.toUpperCase()).append("</bold>\n");
            sb.append("<gray><italic>").append(SUB.getOrDefault(pw.id, "")).append("</italic>\n\n");
            for (Ability a : pw.abilities()) sb.append("<white>▸ ").append(a.name).append("\n");
            sb.append("\n<").append(pw.tag).append(">◆ ◆ ◆");
            card.display = c.getWorld().spawn(c, TextDisplay.class, td -> {
                td.setVisibleByDefault(false);
                td.setPersistent(false);
                td.setBillboard(Display.Billboard.CENTER);
                td.setAlignment(TextDisplay.TextAlignment.CENTER);
                td.setLineWidth(90);
                td.setShadowed(true);
                td.setBrightness(new Display.Brightness(15, 15));
                td.text(mm(sb.toString()));
            });
            apply(card, false);
            player.showEntity(WildPowers.get(), card.display);
            cards.add(card);
        }
        player.sendMessage(mm("<gray>Look at a card and <white>click</white> to choose your power. <dark_gray>(Shift to close, /wp cards to reopen)"));
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        task = new BukkitRunnable() {
            @Override public void run() { tick(); }
        };
        task.runTaskTimer(WildPowers.get(), 2L, 2L);
    }

    private void tick() {
        if (!player.isOnline() || player.isDead() || !player.getWorld().equals(origin.getWorld())
                || player.getLocation().distanceSquared(origin) > 36 || pm.getPower(player) != null) { close(player); return; }
        Location eye = player.getEyeLocation(); Vector look = eye.getDirection();
        int best = -1; double bestDot = 0.975;
        for (int i = 0; i < cards.size(); i++) {
            Vector to = cards.get(i).center.toVector().subtract(eye.toVector()).normalize();
            double d = look.dot(to);
            if (d > bestDot) { bestDot = d; best = i; }
        }
        if (best != hovered) {
            if (hovered >= 0) apply(cards.get(hovered), false);
            hovered = best;
            if (hovered >= 0) {
                apply(cards.get(hovered), true);
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.6f);
            }
        }
        if (hovered >= 0) {
            Power pw = cards.get(hovered).power;
            player.sendActionBar(mm("<" + pw.tag + "><bold>" + pw.name + "</bold> <gray>- click to choose"));
        }
    }

    /** Called when the player left/right clicks while the stage is open. */
    public void click() {
        if (hovered < 0) { player.sendActionBar(mm("<gray>Look at a card, then click.")); return; }
        Card c = cards.get(hovered);
        Power pw = c.power;
        Location at = c.center.clone();
        close(player);
        if (pm.getPower(player) != null) return;
        pm.setPower(player, pw);
        player.sendMessage(mm("<" + pw.tag + ">You chose <bold>" + pw.name + "</bold>! F = power mode, then keys 1-4 cast."));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
        at.getWorld().spawnParticle(Particle.END_ROD, at, 20, 0.4, 0.5, 0.4, 0.05); // visible to nearby players
        pw.activation(player);
    }

    private void teardown() {
        if (task != null) task.cancel();
        for (Card c : cards) if (c.display != null) c.display.remove();
        cards.clear();
    }
}
