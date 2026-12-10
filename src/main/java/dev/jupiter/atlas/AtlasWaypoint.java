package dev.jupiter.atlas;

import dev.jupiter.Jupiter;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;

public enum AtlasWaypoint {
    BLACK_SPOT("black_spot", 0xFF211829, new BlockPos(26, 12, 34)),
    LISTENING_POST("listening_post", 0xFFDB9B54, new BlockPos(15, 7, 22)),
    LANTERN_REFUGE("lantern_refuge", 0xFF77D5C6, new BlockPos(14, 8, 24));

    private final String name;
    private final int color;
    private final BlockPos entrance;

    AtlasWaypoint(String name, int color, BlockPos entrance) {
        this.name = name;
        this.color = color;
        this.entrance = entrance;
    }

    public Text title() {
        return Text.translatable("atlas.jupiter.waypoint." + name);
    }

    public int color() {
        return color;
    }

    BlockPos entrance() {
        return entrance;
    }

    public RegistryKey<Structure> structureKey() {
        return RegistryKey.of(RegistryKeys.STRUCTURE, Jupiter.id(name));
    }
}
