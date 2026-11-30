package net.wildcraft.wildpowers;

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
}
