package dev.jupiter.test;

import dev.jupiter.Jupiter;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class BlackSpotGameTests implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void observatoryGeneratesWithAccessibleArchive(TestContext test) {
        ServerWorld overworld = test.getWorld();
        ServerWorld jupiter = overworld.getServer().getWorld(Jupiter.WORLD);
        var registry = jupiter.getRegistryManager().get(RegistryKeys.STRUCTURE);
        var structure = registry.entryOf(RegistryKey.of(RegistryKeys.STRUCTURE, Jupiter.id("black_spot")));
        var valid = RegistryEntryList.of(structure);

        var located = jupiter.getChunkManager().getChunkGenerator()
                .locateStructure(jupiter, valid, BlockPos.ORIGIN, 12, false);
        test.assertTrue(located != null, "The Black Spot could not be located on Jupiter");
        var elsewhere = overworld.getChunkManager().getChunkGenerator()
                .locateStructure(overworld, valid, BlockPos.ORIGIN, 1, false);
        test.assertTrue(elsewhere == null, "The Black Spot generated in the Overworld");

        BlockPos at = located.getFirst();
        var chunk = jupiter.getChunk(at.getX() >> 4, at.getZ() >> 4);
        var start = jupiter.getStructureAccessor().getStructureStart(
                ChunkSectionPos.from(chunk.getPos(), 0), structure.value(), chunk);
        test.assertTrue(start != null && start.hasChildren(), "The located structure did not generate");
        var piece = (PoolStructurePiece) start.getChildren().getFirst();

        for (int z = 24; z <= 30; z++) {
            BlockPos stair = at(piece, 26, 4 + z - 24, z);
            test.assertTrue(jupiter.getBlockState(stair).isOf(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS),
                    "The entrance staircase is missing at " + stair);
            for (int clearance = 1; clearance <= 2; clearance++) {
                test.assertTrue(jupiter.getBlockState(stair.up(clearance)).isAir(),
                        "The entrance staircase is obstructed at " + stair.up(clearance));
            }
        }

        verifyJournal(test, jupiter, at(piece, 21, 5, 16), "Field Log 07");
        verifyJournal(test, jupiter, at(piece, 31, 5, 16), "Last Watch");
        var vault = jupiter.getBlockEntity(at(piece, 26, 5, 14));
        test.assertTrue(vault instanceof ChestBlockEntity, "The archive vault is missing its chest");
        var chest = (ChestBlockEntity) vault;
        test.assertEquals(chest.getLootTable().getValue(), Jupiter.id("chests/black_spot_vault"), "Vault loot table");
        var barrel = (BarrelBlockEntity) jupiter.getBlockEntity(at(piece, 32, 5, 22));
        test.assertTrue(barrel != null, "The archive supply barrel is missing");
        test.assertEquals(barrel.getLootTable().getValue(), Jupiter.id("chests/black_spot_supplies"), "Supply loot table");

        var contexts = new LootContextParameterSet.Builder(jupiter)
                .add(LootContextParameters.ORIGIN, Vec3d.ofCenter(chest.getPos())).build(LootContextTypes.CHEST);
        var tables = jupiter.getServer().getReloadableRegistries();
        var loot = tables.getLootTable(chest.getLootTable()).generateLoot(contexts);
        test.assertTrue(loot.stream().noneMatch(stack -> stack.isOf(Jupiter.KEY_FRAGMENT)),
                "The vault dropped a Key Fragment");
        test.assertTrue(loot.stream().anyMatch(stack -> stack.isOf(Items.SPYGLASS)
                        && stack.getName().getString().equals("Storm Survey Lens")),
                "The vault did not drop the named Storm Survey Lens");
        var supplies = tables.getLootTable(barrel.getLootTable()).generateLoot(contexts);
        test.assertTrue(!supplies.isEmpty(), "The supply barrel had no loot");
        test.assertTrue(supplies.stream().noneMatch(stack -> stack.isOf(Jupiter.KEY_FRAGMENT)),
                "The supply barrel dropped a Key Fragment");

        BlockPos preview = at(piece, 26, 12, 34);
        test.assertTrue(jupiter.getBlockState(preview).isAir() && jupiter.getBlockState(preview.up()).isAir()
                && jupiter.getBlockState(preview.down()).isSolidBlock(jupiter, preview.down()),
                "The observatory preview entrance is obstructed");
        Jupiter.LOGGER.info("Black Spot preview: {} {} {} yaw {}", preview.getX(), preview.getY(), preview.getZ(),
                (int) piece.getRotation().rotate(Direction.NORTH).asRotation());
        test.complete();
    }

    private static BlockPos at(PoolStructurePiece piece, int x, int y, int z) {
        return piece.getPos().add(new BlockPos(x, y, z).rotate(piece.getRotation()));
    }

    private static void verifyJournal(TestContext test, ServerWorld world, BlockPos pos, String title) {
        var entity = world.getBlockEntity(pos);
        test.assertTrue(entity instanceof LecternBlockEntity, "Missing journal lectern at " + pos);
        ItemStack book = ((LecternBlockEntity) entity).getBook();
        test.assertTrue(book.isOf(Items.WRITTEN_BOOK), "The lectern at " + pos + " has no written journal");
        var content = book.get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        test.assertTrue(content != null && content.title().raw().equals(title)
                && content.getPages(false).size() == 2, "The journal at " + pos + " could not be read");
    }
}
