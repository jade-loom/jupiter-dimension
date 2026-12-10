package dev.jupiter.atlas;

import dev.jupiter.Jupiter;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public final class JupiterAtlasItem extends Item {
    public JupiterAtlasItem() {
        super(new Settings().maxCount(1));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (user instanceof ServerPlayerEntity player) {
            var jupiter = player.getServer().getWorld(Jupiter.WORLD);
            if (jupiter == null) {
                player.sendMessage(Text.translatable("message.jupiter.world_missing"), true);
                return TypedActionResult.fail(stack);
            }
            player.openHandledScreen(new Factory(AtlasDestinations.forWorld(jupiter)));
        }
        return TypedActionResult.success(stack, world.isClient);
    }

    private record Factory(AtlasDestinations destinations) implements ExtendedScreenHandlerFactory<AtlasDestinations> {
        @Override public AtlasDestinations getScreenOpeningData(ServerPlayerEntity player) { return destinations; }
        @Override public Text getDisplayName() { return Text.translatable("item.jupiter.jupiter_atlas"); }
        @Override
        public ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity player) {
            return new AtlasScreenHandler(syncId, inventory, destinations);
        }
    }
}
