package dev.jupiter.world;

import dev.jupiter.Jupiter;
import dev.jupiter.entity.FlyingKey;
import java.util.ArrayList;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;

public final class KeySpawning {
    public static final int MIN_FLOCK_SIZE = 6;
    public static final int MAX_FLOCK_SIZE = 7;
    private static final int SPAWN_INTERVAL = 20;
    private static final int GROUPS_PER_WAVE = 5;
    private static final int MAX_LOCAL_DISTANCE = 72;
    private static final int SAFE_DISTANCE = 13;

    private KeySpawning() {}

    public static void tick(ServerWorld world) {
        if (!world.getRegistryKey().equals(Jupiter.WORLD) || world.getTime() % SPAWN_INTERVAL != 0
                || !world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) {
            return;
        }

        Random random = world.getRandom();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }
            int occupied = world.getEntitiesByClass(FlyingKey.class, player.getBoundingBox().expand(MAX_LOCAL_DISTANCE),
                    FlyingKey::isAlive).size();
            int capacity = Jupiter.CONFIG.localSpawnCap() - occupied;
            for (int group = 0; group < GROUPS_PER_WAVE && capacity >= MIN_FLOCK_SIZE; group++) {
                capacity -= spawnGroup(world, player, random, capacity);
            }
        }
    }

    private static int spawnGroup(ServerWorld world, ServerPlayerEntity player, Random random, int capacity) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int distance = random.nextBetween(18, 49);
            int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
            int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
            BlockPos center = hoverPoint(world, x, z, random);
            if (center == null || Math.abs(center.getY() - player.getY()) > 38 || !hasSpace(world, center)) {
                continue;
            }
            int size = random.nextBetween(MIN_FLOCK_SIZE, Math.min(MAX_FLOCK_SIZE, capacity));
            FlyingKey leader = prepareKey(world, center, random);
            if (leader == null) {
                continue;
            }
            var flock = new ArrayList<FlyingKey>(size);
            flock.add(leader);
            for (int tries = 0; flock.size() < size && tries < 32; tries++) {
                BlockPos member = center.add(random.nextBetween(-4, 4), random.nextBetween(-2, 2), random.nextBetween(-4, 4));
                if (!hasSpace(world, member)) continue;
                FlyingKey key = prepareKey(world, member, random);
                if (key != null && flock.stream().noneMatch(peer -> peer.squaredDistanceTo(key) < 1.5)) {
                    flock.add(key);
                }
            }
            if (flock.size() != size) continue;

            for (int i = 0; i < size; i++) {
                FlyingKey key = flock.get(i);
                key.initialize(world, world.getLocalDifficulty(key.getBlockPos()), SpawnReason.NATURAL, null);
                key.joinFlock(leader);
                if (!world.spawnEntity(key)) {
                    // Spawn restrictions from other mods can reject a member. Keep natural flocks complete.
                    flock.subList(0, i).forEach(FlyingKey::discard);
                    return 0;
                }
            }
            return size;
        }
        return 0;
    }

    private static BlockPos hoverPoint(ServerWorld world, int x, int z, Random random) {
        if (!world.isChunkLoaded(ChunkPos.toLong(x >> 4, z >> 4))) {
            return null;
        }
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) + random.nextBetween(2, 16);
        return new BlockPos(x, y, z);
    }

    private static boolean hasSpace(ServerWorld world, BlockPos pos) {
        return !world.isOutOfHeightLimit(pos.up()) && world.getWorldBorder().contains(pos)
                && world.isChunkLoaded(ChunkPos.toLong(pos))
                && world.getBlockState(pos).isAir() && world.getBlockState(pos.up()).isAir()
                && !world.isPlayerInRange(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, SAFE_DISTANCE);
    }

    private static FlyingKey prepareKey(ServerWorld world, BlockPos pos, Random random) {
        FlyingKey key = Jupiter.FLYING_KEY.create(world);
        if (key == null) {
            return null;
        }
        Vec3d center = Vec3d.ofBottomCenter(pos);
        key.refreshPositionAndAngles(center.x, center.y, center.z, random.nextFloat() * 360, 0);
        if (!world.isSpaceEmpty(key) || !world.getOtherEntities(key, key.getBoundingBox().expand(0.3)).isEmpty()) {
            return null;
        }
        return key;
    }
}
