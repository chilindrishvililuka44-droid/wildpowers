package net.wildcraft.wildpowers;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.List;

public abstract class Power {
    public final String id, name, tag;
    protected final List<Ability> abilities = new ArrayList<>();
    protected Power(String id, String name, String tag) { this.id = id; this.name = name; this.tag = tag; }
    public List<Ability> abilities() { return abilities; }
    /** Unique activation animation, played after every successful cast. */
    public abstract void activation(Player p);

    public Color color() { return Color.fromRGB(Integer.parseInt(tag.substring(1), 16)); }
    public Particle ambientParticle() { return Particle.END_ROD; }

    /** Aura shown around players in power mode; grows with level. */
    public void ambient(Player p, int tick, int level) {
        Location c = p.getLocation().add(0, 0.1, 0);
        int n = Math.min(6, 2 + level / 6);
        for (int i = 0; i < n; i++) {
            double a = tick * 0.35 + i * 2 * Math.PI / n, r = 0.9 + 0.2 * Math.sin(tick * 0.2 + i);
            Location l = c.clone().add(Math.cos(a) * r, 0.15 + ((tick * 0.05 + i * 0.3) % 1.8), Math.sin(a) * r);
            Fx.dust(l, color(), 1.0f, 1, 0.02);
            if (i == 0) Fx.p(l, ambientParticle(), 1, 0.02, 0.02, 0.02, 0.0);
        }
    }
}
