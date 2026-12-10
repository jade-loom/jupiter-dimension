package dev.jupiter.test;

import com.mojang.authlib.GameProfile;
import dev.jupiter.Jupiter;
import dev.jupiter.atlas.AtlasMap;
import dev.jupiter.atlas.AtlasScreenHandler;
import dev.jupiter.atlas.AtlasWaypoint;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.c2s.play.ButtonClickC2SPacket;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

public final class AtlasGameTests implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void craftNavigateAndReturn(TestContext test) {
        ServerWorld overworld = test.getWorld();
        ServerWorld jupiter = overworld.getServer().getWorld(Jupiter.WORLD);
        BlockPos origin = test.getAbsolutePos(new BlockPos(2, 2, 2));
        overworld.setBlockState(origin.down(), Blocks.STONE.getDefaultState());
        ServerPlayerEntity player = connect(overworld, origin);
        ItemStack craft = craftAtlas(overworld);
        test.assertTrue(craft.isOf(Jupiter.ATLAS) && craft.getCount() == 1, "The Atlas recipe returned the wrong item");
        player.setStackInHand(Hand.MAIN_HAND, craft);

        AtlasScreenHandler atlas = open(test, player);
        var destinations = atlas.destinations();
        for (var waypoint : AtlasWaypoint.values()) {
            test.assertTrue(destinations.get(waypoint).isPresent(), "Missing Atlas marker for " + waypoint);
        }
        checkSite(test, jupiter, AtlasWaypoint.LISTENING_POST, destinations.listeningPost().orElseThrow(),
                new BlockPos(11, 7, 7), new BlockPos(19, 7, 7), "Tuning Notes", Items.SPYGLASS.getDefaultStack());
        checkSite(test, jupiter, AtlasWaypoint.LANTERN_REFUGE, destinations.lanternRefuge().orElseThrow(),
                new BlockPos(10, 8, 8), new BlockPos(20, 8, 9), "The Lamp Ledger", Jupiter.ATLAS.getDefaultStack());

        player.networkHandler.onButtonClick(new ButtonClickC2SPacket(atlas.syncId + 1, AtlasWaypoint.BLACK_SPOT.ordinal()));
        player.networkHandler.onButtonClick(new ButtonClickC2SPacket(atlas.syncId, Integer.MAX_VALUE));
        test.assertTrue(player.getServerWorld() == overworld, "An invalid screen selection triggered travel");

        player.networkHandler.onButtonClick(new ButtonClickC2SPacket(atlas.syncId, AtlasWaypoint.BLACK_SPOT.ordinal()));
        BlockPos blackSpot = destinations.blackSpot().orElseThrow();
        test.assertTrue(player.getServerWorld() == jupiter && player.getBlockPos().getManhattanDistance(blackSpot) <= 8,
                "The Black Spot action did not teleport to the observatory");
        test.assertTrue(player.currentScreenHandler == player.playerScreenHandler, "The Atlas stayed open after travel");
        player.onTeleportationDone();
        player.getItemCooldownManager().remove(Jupiter.ATLAS);

        int x = -410;
        int z = 280;
        atlas = open(test, player);
        player.networkHandler.onButtonClick(new ButtonClickC2SPacket(atlas.syncId,
                AtlasMap.surfaceButton(AtlasMap.longitude(x), AtlasMap.latitude(z))));
        test.assertTrue(player.getServerWorld() == jupiter
                && Math.abs(player.getBlockX() - x) <= 4 && Math.abs(player.getBlockZ() - z) <= 4,
                "A surface selection went to the wrong Jupiter coordinates");

        player.getServer().getCommandManager().executeWithPrefix(player.getCommandSource(), "jupiter return");
        test.assertTrue(player.getServerWorld() == overworld && player.getBlockPos().getManhattanDistance(origin) <= 4,
                "The return command did not preserve the point where Atlas travel began");
        player.getServer().getPlayerManager().remove(player);
        test.complete();
    }

    private static void checkSite(TestContext test, ServerWorld world, AtlasWaypoint waypoint, BlockPos entrance,
                                  BlockPos bookOffset, BlockPos chestOffset, String title, ItemStack guaranteed) {
        var type = world.getRegistryManager().get(RegistryKeys.STRUCTURE).entryOf(waypoint.structureKey()).value();
        var start = world.getStructureAccessor().getStructureAt(entrance, type);
        test.assertTrue(start.hasChildren(), "The Atlas waypoint was outside the generated " + waypoint);
        var piece = (PoolStructurePiece) start.getChildren().getFirst();
        test.assertTrue(world.getBlockState(entrance).isAir() && world.getBlockState(entrance.up()).isAir()
                && world.getBlockState(entrance.down()).isSolidBlock(world, entrance.down()), "Obstructed entrance at " + waypoint);

        var lectern = world.getBlockEntity(piece.getPos().add(bookOffset.rotate(piece.getRotation())));
        test.assertTrue(lectern instanceof LecternBlockEntity, "Missing journal at " + waypoint);
        var content = ((LecternBlockEntity) lectern).getBook().get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        test.assertTrue(content != null && content.title().raw().equals(title)
                && content.getPages(false).size() == 2, "Journal did not load at " + waypoint);

        BlockPos chestPos = piece.getPos().add(chestOffset.rotate(piece.getRotation()));
        var entity = world.getBlockEntity(chestPos);
        test.assertTrue(entity instanceof ChestBlockEntity, "Missing loot chest at " + waypoint);
        var chest = (ChestBlockEntity) entity;
        var table = world.getServer().getReloadableRegistries().getLootTable(chest.getLootTable());
        var context = new LootContextParameterSet.Builder(world).add(LootContextParameters.ORIGIN, Vec3d.ofCenter(chestPos))
                .build(LootContextTypes.CHEST);
        var loot = table.generateLoot(context);
        test.assertTrue(loot.stream().anyMatch(stack -> stack.isOf(guaranteed.getItem())),
                "Loot chest did not contain its guaranteed item at " + waypoint);
        test.assertTrue(loot.stream().noneMatch(stack -> stack.isOf(Jupiter.KEY_FRAGMENT)),
                "A structure chest dropped a Key Fragment at " + waypoint);
    }

    private static ItemStack craftAtlas(ServerWorld world) {
        var grid = CraftingRecipeInput.create(3, 3, List.of(
                ItemStack.EMPTY, Items.AMETHYST_SHARD.getDefaultStack(), ItemStack.EMPTY,
                Items.COPPER_INGOT.getDefaultStack(), Items.SPYGLASS.getDefaultStack(), Items.COPPER_INGOT.getDefaultStack(),
                ItemStack.EMPTY, Items.REDSTONE.getDefaultStack(), ItemStack.EMPTY));
        return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, grid, world).orElseThrow()
                .value().craft(grid, world.getRegistryManager());
    }

    private static AtlasScreenHandler open(TestContext test, ServerPlayerEntity player) {
        player.getMainHandStack().use(player.getWorld(), player, Hand.MAIN_HAND);
        test.assertTrue(player.currentScreenHandler instanceof AtlasScreenHandler, "Right-click did not open the Atlas");
        return (AtlasScreenHandler) player.currentScreenHandler;
    }

    private static ServerPlayerEntity connect(ServerWorld world, BlockPos origin) {
        var profile = new GameProfile(UUID.randomUUID(), "AtlasTester");
        var data = ConnectedClientData.createDefault(profile, false);
        var player = new ServerPlayerEntity(world.getServer(), world, profile, data.syncedOptions());
        var connection = new ClientConnection(NetworkSide.SERVERBOUND);
        new EmbeddedChannel(connection);
        world.getServer().getPlayerManager().onPlayerConnect(connection, player, data);
        player.changeGameMode(GameMode.SURVIVAL);
        var position = Vec3d.ofBottomCenter(origin);
        player.refreshPositionAndAngles(position.x, position.y, position.z, 0, 0);
        return player;
    }
}
