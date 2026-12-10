package dev.jupiter.test;

import com.mojang.authlib.GameProfile;
import dev.jupiter.Jupiter;
import dev.jupiter.entity.FlyingKey;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;

public final class JupiterGameTests implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void dimensionPortalAndGravity(TestContext test) {
        ServerWorld overworld = test.getWorld();
        ServerWorld jupiter = jupiter(test);
        ServerPlayerEntity player = connect(test, "PortalTester");
        BlockPos portal = test.getAbsolutePos(new BlockPos(2, 2, 2));
        for (BlockPos floor : BlockPos.iterate(portal.add(-2, -1, -2), portal.add(2, -1, 2))) {
            overworld.setBlockState(floor, Blocks.STONE.getDefaultState());
        }
        overworld.setBlockState(portal, Jupiter.PORTAL.getDefaultState());
        pose(player, Vec3d.ofBottomCenter(portal.south()));
        player.setNoGravity(false);
        near(test, player.getFinalGravity(), 0.08, "Overworld player gravity before travel");

        usePortal(player, portal);
        test.assertTrue(player.getServerWorld() == jupiter, "The crafted portal did not enter Jupiter");
        near(test, player.getFinalGravity(), 0.04, "Jupiter player gravity");
        test.assertFalse(jupiter.getBiome(player.getBlockPos()).value().hasPrecipitation(), "Jupiter allows precipitation");
        test.assertFalse(player.handleFallDamage(55, 1, jupiter.getDamageSources().fall()), "Jupiter applied fall damage");
        test.assertTrue(player.isInvulnerableTo(jupiter.getDamageSources().fall()), "Direct fall damage bypassed Jupiter");

        var mutedTerrain = new HashSet<Block>();
        for (int x = -24; x <= 24; x += 8) {
            for (int z = -24; z <= 24; z += 8) {
                var surface = surface(jupiter, x, z);
                for (int depth = 1; depth <= 16; depth++) {
                    mutedTerrain.add(jupiter.getBlockState(surface.down(depth)).getBlock());
                }
            }
        }
        test.assertTrue(mutedTerrain.contains(Blocks.ORANGE_TERRACOTTA)
                && mutedTerrain.contains(Blocks.BROWN_TERRACOTTA)
                && mutedTerrain.contains(Blocks.RED_TERRACOTTA)
                && mutedTerrain.stream().anyMatch(block -> block == Blocks.WHITE_TERRACOTTA || block == Blocks.SMOOTH_SANDSTONE),
                "Jupiter terrain did not generate the expected layered palette: " + mutedTerrain);

        double high = player.getY() + 22;
        ItemEntity lowGravityItem = new ItemEntity(jupiter, player.getX(), high, player.getZ(), new ItemStack(Items.STICK));
        ItemEntity normalItem = new ItemEntity(overworld, portal.getX() + 0.5, high, portal.getZ() + 0.5, new ItemStack(Items.STICK));
        lowGravityItem.setVelocity(Vec3d.ZERO);
        normalItem.setVelocity(Vec3d.ZERO);
        near(test, lowGravityItem.getFinalGravity(), normalItem.getFinalGravity() * 0.5, "Jupiter item gravity");
        lowGravityItem.tick();
        normalItem.tick();
        near(test, high - lowGravityItem.getY(), (high - normalItem.getY()) * 0.5, "Dropped item movement");

        BlockPos gateway = null;
        for (BlockPos candidate : BlockPos.iterateOutwards(player.getBlockPos(), 5, 4, 5)) {
            if (jupiter.getBlockState(candidate).isOf(Jupiter.PORTAL)) {
                gateway = candidate.toImmutable();
                break;
            }
        }
        test.assertTrue(gateway != null, "Arrival gateway missing");
        player.setPortalCooldown(0);
        usePortal(player, gateway);
        test.assertTrue(player.getServerWorld() == overworld && player.getBlockPos().getManhattanDistance(portal) <= 5,
                "Exit portal did not return to the Overworld anchor");
        near(test, player.getFinalGravity(), 0.08, "Overworld player gravity after travel");

        PigEntity pig = EntityType.PIG.create(overworld);
        test.assertTrue(pig.handleFallDamage(7, 1, overworld.getDamageSources().fall()) && pig.getHealth() < 10,
                "Overworld fall damage was not restored");
        var jupiterSource = player.getCommandSource();
        test.assertFalse(jupiterSource.getWorld() == jupiter, "Player command context did not update after return");
        player.setPortalCooldown(0);
        usePortal(player, portal);
        jupiter.getServer().getCommandManager().executeWithPrefix(player.getCommandSource(), "jupiter return");
        test.assertTrue(player.getServerWorld() == overworld, "Emergency return command did not work for a survival player");
        disconnect(player);
        test.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 760)
    public void aggressionAndCharges(TestContext test) {
        ServerWorld world = jupiter(test);
        ServerPlayerEntity miner = connect(test, "KeyMiner");
        ServerPlayerEntity survivor = connect(test, "KeyBystander");
        BlockPos base = surface(world, 112, 24).up(8);
        Vec3d center = Vec3d.ofBottomCenter(base);
        send(miner, world, center.add(-1, 0, 0));
        send(survivor, world, center.add(2, 0, 0));

        FlyingKey first = keyAt(world, center.add(0, 0, 4));
        FlyingKey second = keyAt(world, center.add(-2, 0, 5));
        FlyingKey outside = keyAt(world, center.add(0, 0, 23));
        BlockPos block = base.north(2);
        world.setBlockState(block, Blocks.DIRT.getDefaultState());

        test.runAtTick(12, () -> {
            test.assertTrue(first.getTarget() == null && second.getTarget() == null, "Flying Keys attacked an unprovoked player");
            test.assertTrue(miner.interactionManager.tryBreakBlock(block), "Could not break the test block");
        });
        test.runAtTick(16, () -> {
            test.assertTrue(first.getTarget() == miner && second.getTarget() == miner, "Block breaking did not provoke the group");
            test.assertTrue(outside.getTarget() == null, "A key beyond the provocation radius was alerted");
            test.assertTrue(!survivor.isRemoved() && survivor.getHealth() == 20, "An innocent player took damage");
        });
        test.runAtTick(90, () -> {
            test.assertTrue(miner.getHealth() < 20 && miner.isAlive(),
                    "The Flying Keys did not land a charge (health " + miner.getHealth() + ", phase "
                            + first.flightPhase() + ", distance " + first.distanceTo(miner) + ")");
            test.assertTrue(survivor.getHealth() == 20, "A charge hit the innocent player");
            miner.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 700, 4));
            survivor.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 700, 4));
            pose(miner, center.add(0, 0, -55));
            pose(survivor, first.getPos().add(0, 0, -2));
            first.damage(world.getDamageSources().playerAttack(survivor), 1);
        });
        test.runAtTick(94, () -> {
            test.assertTrue(first.getTarget() == survivor && second.getTarget() == survivor,
                    "Attacking one key did not independently provoke its neighbors");
        });
        test.runAtTick(125, () -> {
            pose(miner, first.getPos().add(0, 0, -1.5));
            pose(survivor, center.add(0, 0, 55));
        });
        test.runAtTick(129, () -> {
            test.assertTrue(first.getTarget() == miner, "The second player overwrote the first player's aggression");
            pose(miner, center.add(0, 0, -55));
        });
        test.runAtTick(728, () -> {
            pose(survivor, first.getPos().add(0, 0, -1.5));
        });
        test.runAtTick(737, () -> {
            test.assertTrue(first.getTarget() == null, "Flying Key retained aggression over 30 seconds after losing sight");
            first.discard();
            second.discard();
            outside.discard();
            disconnect(miner);
            disconnect(survivor);
            test.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 260)
    public void naturalSpawns(TestContext test) {
        ServerWorld world = jupiter(test);
        world.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(true, world.getServer());
        ServerPlayerEntity player = connect(test, "SpawnObserver");
        BlockPos surface = surface(world, -128, -32);
        send(player, world, Vec3d.ofBottomCenter(surface.up(3)));
        int centerX = surface.getX() >> 4;
        int centerZ = surface.getZ() >> 4;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                world.setChunkForced(centerX + dx, centerZ + dz, true);
            }
        }

        test.runAtTick(210, () -> {
            Box area = player.getBoundingBox().expand(72);
            var keys = world.getEntitiesByClass(FlyingKey.class, area, FlyingKey::isAlive);
            int cap = Jupiter.CONFIG.localSpawnCap();
            int minimum = cap < 6 ? 0 : Math.min(48, Math.max(6, cap - 5));
            test.assertTrue(keys.size() >= minimum && keys.size() <= cap,
                    "Expected " + minimum + "–" + cap + " naturally spawned keys, found " + keys.size());
            Jupiter.LOGGER.info("Measured {} naturally spawned Flying Keys around a player after 210 ticks (cap {})",
                    keys.size(), cap);
            var flockIds = new HashSet<UUID>();
            for (FlyingKey key : keys) {
                test.assertTrue(key.getFlockId() != null, "A naturally spawned key had no flock");
                flockIds.add(key.getFlockId());
            }
            var flocks = new HashMap<UUID, List<FlyingKey>>();
            for (var entity : world.iterateEntities()) {
                if (entity instanceof FlyingKey key && key.isAlive() && flockIds.contains(key.getFlockId())) {
                    flocks.computeIfAbsent(key.getFlockId(), ignored -> new ArrayList<>()).add(key);
                }
            }
            for (var flock : flocks.values()) {
                test.assertTrue(flock.size() == 6 || flock.size() == 7,
                        "A natural flock contained " + flock.size() + " keys");
                for (FlyingKey key : flock) {
                    test.assertTrue(flock.stream().noneMatch(peer -> peer.squaredDistanceTo(key) > 400),
                            "A natural flock drifted apart");
                }
            }
            Jupiter.LOGGER.info("Verified {} natural flocks of six or seven that stayed together", flocks.size());
            var otherMobs = world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class, area,
                    mob -> !(mob instanceof FlyingKey));
            test.assertTrue(otherMobs.isEmpty(), "A vanilla mob spawned naturally on Jupiter");
            flocks.values().forEach(flock -> flock.forEach(FlyingKey::discard));
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    world.setChunkForced(centerX + dx, centerZ + dz, false);
                }
            }
            disconnect(player);
            test.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 140)
    public void recipesLootAndBlade(TestContext test) {
        ServerWorld world = test.getWorld();
        ItemStack fragment = new ItemStack(Jupiter.KEY_FRAGMENT);
        ItemStack blade = craft(world, List.of(
                ItemStack.EMPTY, fragment, ItemStack.EMPTY,
                fragment, new ItemStack(Items.DIAMOND_SWORD), fragment,
                ItemStack.EMPTY, fragment, ItemStack.EMPTY));
        test.assertTrue(blade.isOf(Jupiter.O_ALGO_BLADE) && blade.getCount() == 1, "Blade recipe returned the wrong item");
        test.assertTrue(blade.getMaxDamage() == 2031 && blade.getMaxCount() == 1 && fragment.getMaxCount() == 64,
                "Incorrect durability or stack limits");
        test.assertTrue(blade.getItem().canRepair(blade, fragment), "Blade rejected Key Fragment repair");

        ItemStack copper = new ItemStack(Items.COPPER_INGOT);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        test.assertTrue(craft(world, List.of(copper, redstone, copper,
                redstone, new ItemStack(Items.QUARTZ), redstone,
                copper, redstone, copper)).isOf(Jupiter.PORTAL_ITEM), "Portal recipe returned the wrong item");

        var looting = world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).entryOf(Enchantments.LOOTING);
        var sharpness = world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).entryOf(Enchantments.SHARPNESS);
        test.assertTrue(looting.value().isAcceptableItem(blade) && sharpness.value().isAcceptableItem(blade),
                "Blade rejected standard sword enchantments");

        ServerPlayerEntity player = connect(test, "BladeTester");
        Vec3d center = test.getAbsolute(Vec3d.ofBottomCenter(new BlockPos(2, 2, 2)));
        send(player, world, center);
        player.setStackInHand(Hand.MAIN_HAND, blade);
        test.runAtEveryTick(() -> {
            if (!player.isRemoved()) {
                player.playerTick();
            }
        });
        PigEntity first = EntityType.PIG.spawn(world, BlockPos.ofFloored(center.add(1, 0, 0)), SpawnReason.COMMAND);
        PigEntity second = EntityType.PIG.spawn(world, BlockPos.ofFloored(center.add(0, 0, 1)), SpawnReason.COMMAND);
        first.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(40);
        first.setHealth(40);
        second.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(80);
        second.setHealth(80);

        test.runAtTick(16, () -> {
            near(test, player.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE), 10, "Blade attack damage");
            near(test, player.getAttributeValue(EntityAttributes.GENERIC_ATTACK_SPEED), 1.6, "Blade attack speed");
            player.attack(first);
            test.assertTrue(first.hasStatusEffect(Jupiter.BUOYANCY), "Successful attack did not lift its victim");
            test.assertTrue(first.getStatusEffect(Jupiter.BUOYANCY).getDuration() == 40, "Lift duration is not 40 ticks");
            test.assertTrue(blade.getDamage() == 1, "Successful attack did not consume one durability");
            test.assertTrue(player.getItemCooldownManager().isCoolingDown(Jupiter.O_ALGO_BLADE), "Five-second cooldown did not begin");
            player.attack(second);
            test.assertFalse(second.hasStatusEffect(Jupiter.BUOYANCY), "Cooldown allowed a second lift");
        });
        test.runAtTick(29, () -> test.assertTrue(first.getVelocity().y > 0 || first.getY() > center.y + 0.5,
                "Affected victim did not rise"));
        test.runAtTick(58, () -> {
            test.assertFalse(first.hasStatusEffect(Jupiter.BUOYANCY), "Lift did not expire after two seconds");
            near(test, first.getFinalGravity(), 0.08, "Default gravity after temporary buoyancy");
            test.assertTrue(player.getItemCooldownManager().isCoolingDown(Jupiter.O_ALGO_BLADE), "Cooldown expired early");
            verifyLoot(test, player, blade);
        });
        test.runAtTick(117, () -> {
            test.assertFalse(player.getItemCooldownManager().isCoolingDown(Jupiter.O_ALGO_BLADE), "Cooldown exceeded five seconds");
            player.attack(second);
            test.assertTrue(second.hasStatusEffect(Jupiter.BUOYANCY), "Ability could not activate after cooldown");
            disconnect(player);
            test.complete();
        });
    }

    private static void verifyLoot(TestContext test, ServerPlayerEntity killer, ItemStack blade) {
        ServerWorld world = test.getWorld();
        FlyingKey key = Jupiter.FLYING_KEY.create(world);
        near(test, key.getMaxHealth(), 20, "Flying Key health");
        near(test, key.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE), 4, "Flying Key damage");
        near(test, key.getAttributeValue(EntityAttributes.GENERIC_FOLLOW_RANGE), 24, "Flying Key detection");

        assertDropThreshold(test, killer, key, 0.005F);
        FlyingKey leader = Jupiter.FLYING_KEY.create(world);
        leader.joinFlock(leader);
        key.joinFlock(leader);
        assertDropThreshold(test, killer, key, 0.005F);
        assertDropThreshold(test, killer, leader, 0.025F);

        ItemStack enchanted = blade.copy();
        enchanted.addEnchantment(world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).entryOf(Enchantments.LOOTING), 3);
        killer.setStackInHand(Hand.MAIN_HAND, enchanted);
        assertDropThreshold(test, killer, key, 0.005F);
        assertDropThreshold(test, killer, leader, 0.025F);
        killer.setStackInHand(Hand.MAIN_HAND, blade);
    }

    private static void assertDropThreshold(TestContext test, ServerPlayerEntity killer, FlyingKey key, float chance) {
        ServerWorld world = test.getWorld();
        var damage = world.getDamageSources().playerAttack(killer);
        var table = world.getServer().getReloadableRegistries().getLootTable(key.getLootTable());
        var context = new LootContextParameterSet.Builder(world)
                .add(LootContextParameters.THIS_ENTITY, key)
                .add(LootContextParameters.ORIGIN, key.getPos())
                .add(LootContextParameters.DAMAGE_SOURCE, damage)
                .add(LootContextParameters.ATTACKING_ENTITY, killer)
                .add(LootContextParameters.DIRECT_ATTACKING_ENTITY, killer)
                .add(LootContextParameters.LAST_DAMAGE_PLAYER, killer)
                .build(LootContextTypes.ENTITY);
        test.assertEquals(fragmentCount(roll(table, context, Math.nextDown(chance))), 1,
                "A successful roll must drop exactly one Key Fragment");
        test.assertEquals(fragmentCount(roll(table, context, chance)), 0,
                "A roll at the probability threshold must drop no Key Fragments");
    }

    private static List<ItemStack> roll(LootTable table, LootContextParameterSet context, float value) {
        return table.generateLoot(context, new CheckedRandom(0) {
            @Override
            public float nextFloat() {
                return value;
            }
        });
    }

    private static int fragmentCount(List<ItemStack> stacks) {
        return stacks.stream().filter(stack -> stack.isOf(Jupiter.KEY_FRAGMENT)).mapToInt(ItemStack::getCount).sum();
    }

    private static ItemStack craft(ServerWorld world, List<ItemStack> stacks) {
        var grid = CraftingRecipeInput.create(3, 3, stacks);
        return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, grid, world).orElseThrow()
                .value().craft(grid, world.getRegistryManager());
    }

    private static FlyingKey keyAt(ServerWorld world, Vec3d pos) {
        FlyingKey key = Jupiter.FLYING_KEY.create(world);
        key.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        key.initialize(world, world.getLocalDifficulty(key.getBlockPos()), SpawnReason.COMMAND, null);
        world.spawnEntity(key);
        return key;
    }

    private static BlockPos surface(ServerWorld world, int x, int z) {
        world.getChunk(x >> 4, z >> 4);
        return world.getTopPosition(Heightmap.Type.MOTION_BLOCKING, new BlockPos(x, 0, z));
    }

    private static void usePortal(ServerPlayerEntity player, BlockPos portal) {
        ServerWorld world = player.getServerWorld();
        world.getBlockState(portal).onUse(world, player, new BlockHitResult(Vec3d.ofCenter(portal), Direction.NORTH, portal, false));
    }

    private static ServerWorld jupiter(TestContext test) {
        ServerWorld world = test.getWorld().getServer().getWorld(Jupiter.WORLD);
        test.assertTrue(world != null, "Jupiter failed to load");
        return world;
    }

    private static void near(TestContext test, double actual, double expected, String name) {
        test.assertTrue(Math.abs(actual - expected) < 0.0001, name + " was " + actual + ", expected " + expected);
    }

    private static ServerPlayerEntity connect(TestContext test, String name) {
        ServerWorld world = test.getWorld();
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ConnectedClientData data = ConnectedClientData.createDefault(profile, false);
        var player = new ServerPlayerEntity(world.getServer(), world, profile, data.syncedOptions());
        var connection = new ClientConnection(NetworkSide.SERVERBOUND);
        new EmbeddedChannel(connection);
        world.getServer().getPlayerManager().onPlayerConnect(connection, player, data);
        player.changeGameMode(GameMode.SURVIVAL);
        player.setNoGravity(true);
        return player;
    }

    private static void send(ServerPlayerEntity player, ServerWorld world, Vec3d pos) {
        player.teleportTo(new TeleportTarget(world, pos, Vec3d.ZERO, 0, 0, TeleportTarget.ADD_PORTAL_CHUNK_TICKET));
        // Embedded test players have no client to acknowledge the dimension transition.
        player.onTeleportationDone();
    }

    private static void pose(ServerPlayerEntity player, Vec3d pos) {
        player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
    }

    private static void disconnect(ServerPlayerEntity player) {
        player.getServer().getPlayerManager().remove(player);
    }
}
