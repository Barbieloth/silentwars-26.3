package me.barbieloth.silentwars.industry;

import com.mojang.serialization.Codec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.Arrays;

// Resistivity in ohm mm²/m. Ratings are game balance parameters.
public enum Cable {
    COPPER("insulated_cable", .0175, 1.5, 12, 0x352e2a),
    LIGHT("light_cable", .0175, .5, 4, 0xc98a48),
    HEAVY("heavy_cable", .0175, 6, 36, 0x98443e),
    ALUMINIUM("aluminium_cable", .0282, 2.5, 14, 0x748fa8),
    BRASS("brass_cable", .070, 1, 7, 0xb49947),
    NICHROME("nichrome_cable", 1.10, 1, 6, 0x866083);

    public static final Codec<Cable> CODEC = Codec.stringResolver(c -> c.id,
            id -> Arrays.stream(values()).filter(c -> c.id.equals(id)).findFirst().orElse(null));
    public final String id;
    public final double rho, area, amps;
    public final int color;

    Cable(String id,double rho,double area,double amps,int color) {
        this.id=id;
        this.rho=rho;
        this.area=area;
        this.amps=amps;
        this.color=color;
    }

    public Item item() { return Industry.item(id); }

    public static Cable select(ItemStack hand) {
        for (var c : values()) if (hand.is(c.item())) return c;
        return COPPER;
    }
}
