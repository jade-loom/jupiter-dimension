package dev.jupiter.atlas;

import dev.jupiter.Jupiter;
import dev.jupiter.world.JupiterPortal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class AtlasScreenHandler extends ScreenHandler {
    private static final AtlasWaypoint[] WAYPOINTS = AtlasWaypoint.values();
    private final RegistryKey<World> openedIn;
    private final AtlasDestinations destinations;

    public AtlasScreenHandler(int syncId, PlayerInventory inventory, AtlasDestinations destinations) {
        super(Jupiter.ATLAS_HANDLER, syncId);
        this.destinations = destinations;
        this.openedIn = inventory.player.getWorld().getRegistryKey();
    }

    public AtlasDestinations destinations() {
        return destinations;
    }

    @Override
    public boolean onButtonClick(PlayerEntity user, int button) {
        if (!(user instanceof ServerPlayerEntity player) || player.currentScreenHandler != this
                || !canUse(player) || player.getItemCooldownManager().isCoolingDown(Jupiter.ATLAS)) {
            return false;
        }
        var jupiter = player.getServer().getWorld(Jupiter.WORLD);
        if (jupiter == null) return false;

        boolean landmark = button >= 0 && button < WAYPOINTS.length;
        BlockPos target = landmark ? destinations.get(WAYPOINTS[button]).orElse(null) : AtlasMap.surfacePosition(button);
        if (target == null) return false;

        player.getItemCooldownManager().set(Jupiter.ATLAS, 20);
        if (!JupiterPortal.atlasTravel(player, jupiter, target, landmark)) {
            player.sendMessage(Text.translatable("message.jupiter.atlas_no_landing"), true);
            return false;
        }
        return true;
    }

    @Override
    public boolean canUse(PlayerEntity user) {
        return user.isAlive() && !user.isSpectator() && openedIn.equals(user.getWorld().getRegistryKey())
                && (user.getMainHandStack().isOf(Jupiter.ATLAS) || user.getOffHandStack().isOf(Jupiter.ATLAS));
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }
}
