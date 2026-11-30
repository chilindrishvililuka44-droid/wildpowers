package net.wildcraft.wildpowers;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Special card only admins (wildpowers.admin) can pick. Reuses the strongest attacks with its own config. */
public final class AdminPower extends Power {
    public AdminPower() {
        super("admin", "Admin", "#FFB400");
        abilities.add(new ThunderPower.ThunderStrike(this));
        abilities.add(new FirePower.MeteorStrike(this));
        abilities.add(new VoidPower.VoidBeam(this));
        abilities.add(new VoidPower.VoidTeleport(this));
    }

    @Override public Particle ambientParticle() { return Particle.TOTEM_OF_UNDYING; }

    @Override public void activation(Player p) {
        Location c = p.getLocation().add(0, 1, 0);
        Fx.sound(c, Sound.ITEM_TOTEM_USE, 0.6f, 1.2f);
        Fx.p(c, Particle.TOTEM_OF_UNDYING, 30, 0.5, 0.8, 0.5, 0.3);
        Fx.dust(c, Color.fromRGB(255, 180, 0), 1.6f, 14, 0.6);
        Fx.ring(p.getLocation().add(0, 0.2, 0), 1.3, 18, l -> Fx.p(l, Particle.END_ROD, 1, 0, 0.1, 0, 0.03));
    }
}
