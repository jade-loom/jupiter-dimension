package dev.jupiter.world;

import com.mojang.serialization.MapCodec;
import dev.jupiter.Jupiter;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

public final class JupiterPortal extends Block {
    public static final MapCodec<JupiterPortal> CODEC = createCodec(JupiterPortal::new);
    private static final AttachmentType<BlockPos> RETURN_PORTAL =
            AttachmentRegistry.createPersistent(Jupiter.id("return_portal"), BlockPos.CODEC);
    private static final AttachmentType<GlobalPos> ATLAS_RETURN =
            AttachmentRegistry.createPersistent(Jupiter.id("atlas_return"), GlobalPos.CODEC);
    private static final BlockPos SITE = BlockPos.ORIGIN;
    private static final VoxelShape SHAPE = VoxelShapes.union(
            createCuboidShape(1, 0, 1, 15, 2, 15),
            createCuboidShape(2, 2, 5, 14, 12, 11),
            createCuboidShape(3, 12, 5, 13, 14, 11),
            createCuboidShape(5, 14, 5, 11, 16, 11));

    public JupiterPortal(Settings settings) {
        super(settings);
    }

    @Override
    public MapCodec<JupiterPortal> getCodec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.getRegistryKey().equals(World.OVERWORLD) && !world.getRegistryKey().equals(Jupiter.WORLD)) {
            if (!world.isClient) {
                player.sendMessage(Text.translatable("message.jupiter.wrong_world"), true);
            }
            return ActionResult.SUCCESS;
        }
        if (player instanceof ServerPlayerEntity serverPlayer && !serverPlayer.hasPortalCooldown()) {
            if (world.getRegistryKey().equals(Jupiter.WORLD)) {
                leave(serverPlayer);
            } else {
                enter(serverPlayer, pos);
            }
        }
        return ActionResult.success(world.isClient);
    }

    private static void enter(ServerPlayerEntity player, BlockPos origin) {
        ServerWorld destination = player.getServer().getWorld(Jupiter.WORLD);
        if (destination == null) {
            player.sendMessage(Text.translatable("message.jupiter.world_missing"), true);
            return;
        }
        BlockPos gateway = gatewayAt(destination);
        BlockPos landing = findLanding(destination, gateway, player);
        if (landing == null) {
            landing = emergencyLanding(destination, gateway);
        }
        player.removeAttached(ATLAS_RETURN);
        player.setAttached(RETURN_PORTAL, origin.toImmutable());
        travel(player, destination, landing);
        player.sendMessage(Text.translatable("message.jupiter.arrival"), false);
    }

    public static boolean leave(ServerPlayerEntity player) {
        if (!player.getWorld().getRegistryKey().equals(Jupiter.WORLD)) {
            return false;
        }
        GlobalPos atlasOrigin = player.getAttached(ATLAS_RETURN);
        if (atlasOrigin != null) {
            ServerWorld originWorld = player.getServer().getWorld(atlasOrigin.dimension());
            BlockPos safeReturn = originWorld == null ? null : findLanding(originWorld, atlasOrigin.pos(), player);
            player.removeAttached(ATLAS_RETURN);
            if (safeReturn != null) {
                travel(player, originWorld, safeReturn);
                return true;
            }
        }
        ServerWorld overworld = player.getServer().getOverworld();
        BlockPos origin = player.getAttached(RETURN_PORTAL);
        BlockPos landing = origin == null ? null : findLanding(overworld, origin, player);
        if (landing == null) {
            BlockPos spawn = overworld.getSpawnPos();
            landing = findLanding(overworld, spawn, player);
            if (landing == null) {
                BlockPos surface = loadedSurface(overworld, spawn, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES);
                landing = canStand(overworld, surface, player) ? surface : emergencyLanding(overworld, surface);
            }
        }
        travel(player, overworld, landing);
        player.removeAttached(RETURN_PORTAL);
        return true;
    }

    public static boolean atlasTravel(ServerPlayerEntity player, ServerWorld jupiter, BlockPos target, boolean landmark) {
        BlockPos landing = landmark ? findLanding(jupiter, target, player) : null;
        if (landing == null) {
            BlockPos surface = loadedSurface(jupiter, target, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES);
            landing = findLanding(jupiter, surface, player);
        }
        if (landing == null) {
            return false;
        }
        if (!player.getWorld().getRegistryKey().equals(Jupiter.WORLD)) {
            player.removeAttached(RETURN_PORTAL);
            player.setAttached(ATLAS_RETURN, GlobalPos.create(player.getWorld().getRegistryKey(), player.getBlockPos()));
        }
        player.closeHandledScreen();
        travel(player, jupiter, landing);
        return true;
    }

    private static BlockPos gatewayAt(ServerWorld world) {
        BlockPos base = loadedSurface(world, SITE, Heightmap.Type.MOTION_BLOCKING);
        for (int dy = 1; dy >= -12; dy--) {
            BlockPos candidate = base.up(dy);
            if (world.getBlockState(candidate).isOf(Jupiter.PORTAL)) {
                return candidate;
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockState floor = (Math.abs(x) == 2 || Math.abs(z) == 2
                        ? Blocks.CUT_RED_SANDSTONE : Blocks.SMOOTH_RED_SANDSTONE).getDefaultState();
                BlockPos pos = base.add(x, 0, z);
                world.setBlockState(pos, floor);
                world.setBlockState(pos.up(), Blocks.AIR.getDefaultState());
                world.setBlockState(pos.up(2), Blocks.AIR.getDefaultState());
                world.setBlockState(pos.up(3), Blocks.AIR.getDefaultState());
            }
        }
        BlockPos gateway = base.up();
        world.setBlockState(gateway, Jupiter.PORTAL.getDefaultState());
        return gateway;
    }

    private static BlockPos loadedSurface(ServerWorld world, BlockPos pos, Heightmap.Type heightmap) {
        world.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        return world.getTopPosition(heightmap, pos);
    }

    private static BlockPos findLanding(ServerWorld world, BlockPos anchor, ServerPlayerEntity player) {
        for (BlockPos candidate : BlockPos.iterateOutwards(anchor, 4, 3, 4)) {
            if (canStand(world, candidate, player)) {
                return candidate.toImmutable();
            }
        }
        return null;
    }

    private static boolean canStand(ServerWorld world, BlockPos pos, ServerPlayerEntity player) {
        BlockPos floor = pos.down();
        BlockState floorState = world.getBlockState(floor);
        return world.getWorldBorder().contains(pos)
                && floorState.isSideSolidFullSquare(world, floor, Direction.UP)
                && !floorState.isOf(Blocks.MAGMA_BLOCK)
                && world.getBlockState(pos).isAir() && world.getBlockState(pos.up()).isAir()
                && world.isSpaceEmpty(player, new Box(pos.getX() + 0.18, pos.getY(), pos.getZ() + 0.18,
                        pos.getX() + 0.82, pos.getY() + 1.9, pos.getZ() + 0.82));
    }

    private static BlockPos emergencyLanding(ServerWorld world, BlockPos pos) {
        int upper = world.getTopY() - 3;
        BlockPos landing = new BlockPos(pos.getX(), Math.min(upper, Math.max(world.getBottomY() + 2, pos.getY() + 2)), pos.getZ());
        if (!world.getWorldBorder().contains(landing)) {
            landing = BlockPos.ofFloored(world.getWorldBorder().getCenterX(), landing.getY(), world.getWorldBorder().getCenterZ());
        }
        world.setBlockState(landing.down(), Blocks.SMOOTH_RED_SANDSTONE.getDefaultState());
        world.setBlockState(landing, Blocks.AIR.getDefaultState());
        world.setBlockState(landing.up(), Blocks.AIR.getDefaultState());
        return landing;
    }

    private static void travel(ServerPlayerEntity player, ServerWorld destination, BlockPos landing) {
        ServerWorld from = player.getServerWorld();
        from.playSound(null, player.getBlockPos(), Jupiter.PORTAL_TRAVEL, SoundCategory.PLAYERS, 0.65F, 0.9F);
        player.stopRiding();
        player.fallDistance = 0;
        player.teleportTo(new TeleportTarget(destination, Vec3d.ofBottomCenter(landing), Vec3d.ZERO,
                player.getYaw(), player.getPitch(), TeleportTarget.SEND_TRAVEL_THROUGH_PORTAL_PACKET
                .then(TeleportTarget.ADD_PORTAL_CHUNK_TICKET)));
        player.setPortalCooldown(12);
        destination.playSound(null, landing, Jupiter.PORTAL_TRAVEL, SoundCategory.PLAYERS, 0.65F, 1.1F);
    }
}
