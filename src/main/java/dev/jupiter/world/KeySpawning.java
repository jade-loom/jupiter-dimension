package dev.jupiter.world;

import dev.jupiter.Jupiter;
import dev.jupiter.entity.FlyingKey;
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
    private static final int SPAWN_INTERVAL = 100;
    private static final int MAX_LOCAL_DISTANCE = 72;
    private static final int SAFE_DISTANCE = 24;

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
            if (capacity > 0) {
                trySpawn(world, player, random, capacity);
            }
        }
    }

    private static void trySpawn(ServerWorld world, ServerPlayerEntity player, Random random, int capacity) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int distance = random.nextBetween(30, 52);
            int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
            int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
            BlockPos center = hoverPoint(world, x, z, random);
            if (center == null || Math.abs(center.getY() - player.getY()) > 30 || !hasSpace(world, center)) {
                continue;
            }
            int size = capacity == 1 || random.nextInt(4) == 0 ? 1 : random.nextBetween(2, Math.min(5, capacity));
            if (!spawnKey(world, center, random)) {
                continue;
            }
            for (int total = 1, tries = 0; total < size && tries < 20; tries++) {
                BlockPos member = center.add(random.nextBetween(-5, 5), random.nextBetween(-2, 2), random.nextBetween(-5, 5));
                if (hasSpace(world, member) && spawnKey(world, member, random)) {
                    total++;
                }
            }
            return;
        }
    }

    private static BlockPos hoverPoint(ServerWorld world, int x, int z, Random random) {
        if (!world.isChunkLoaded(ChunkPos.toLong(x >> 4, z >> 4))) {
            return null;
        }
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) + random.nextBetween(2, 8);
        return new BlockPos(x, y, z);
    }

    private static boolean hasSpace(ServerWorld world, BlockPos pos) {
        return !world.isOutOfHeightLimit(pos.up()) && world.getWorldBorder().contains(pos)
                && world.isChunkLoaded(ChunkPos.toLong(pos))
                && world.getBlockState(pos).isAir() && world.getBlockState(pos.up()).isAir()
                && !world.isPlayerInRange(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, SAFE_DISTANCE);
    }

    private static boolean spawnKey(ServerWorld world, BlockPos pos, Random random) {
        FlyingKey key = Jupiter.FLYING_KEY.create(world);
        if (key == null) {
            return false;
        }
        Vec3d center = Vec3d.ofBottomCenter(pos);
        key.refreshPositionAndAngles(center.x, center.y, center.z, random.nextFloat() * 360, 0);
        if (!world.isSpaceEmpty(key) || !world.getOtherEntities(key, key.getBoundingBox().expand(0.3)).isEmpty()) {
            return false;
        }
        key.initialize(world, world.getLocalDifficulty(pos), SpawnReason.NATURAL, null);
        return world.spawnEntity(key);
    }
}
