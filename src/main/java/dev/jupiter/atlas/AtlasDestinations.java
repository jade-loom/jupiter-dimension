package dev.jupiter.atlas;

import dev.jupiter.Jupiter;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;

public record AtlasDestinations(Optional<BlockPos> blackSpot, Optional<BlockPos> listeningPost,
                                Optional<BlockPos> lanternRefuge) {
    private static final PacketCodec<RegistryByteBuf, Optional<BlockPos>> POSITION =
            BlockPos.PACKET_CODEC.<RegistryByteBuf>cast().collect(PacketCodecs::optional);
    public static final PacketCodec<RegistryByteBuf, AtlasDestinations> CODEC = PacketCodec.tuple(
            POSITION, AtlasDestinations::blackSpot, POSITION, AtlasDestinations::listeningPost,
            POSITION, AtlasDestinations::lanternRefuge, AtlasDestinations::new);
    private static final AttachmentType<AtlasDestinations> CACHED =
            AttachmentRegistry.create(Jupiter.id("atlas_destinations"));

    public Optional<BlockPos> get(AtlasWaypoint waypoint) {
        return switch (waypoint) {
            case BLACK_SPOT -> blackSpot;
            case LISTENING_POST -> listeningPost;
            case LANTERN_REFUGE -> lanternRefuge;
        };
    }

    static AtlasDestinations forWorld(ServerWorld world) {
        return world.getAttachedOrCreate(CACHED, () -> new AtlasDestinations(locate(world, AtlasWaypoint.BLACK_SPOT),
                locate(world, AtlasWaypoint.LISTENING_POST), locate(world, AtlasWaypoint.LANTERN_REFUGE)));
    }

    private static Optional<BlockPos> locate(ServerWorld world, AtlasWaypoint waypoint) {
        if (!world.getServer().getSaveProperties().getGeneratorOptions().shouldGenerateStructures()) {
            return Optional.empty();
        }
        var registry = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        var entry = registry.getEntry(waypoint.structureKey());
        if (entry.isEmpty()) {
            return Optional.empty();
        }

        var structures = RegistryEntryList.of(entry.get());
        var found = world.getChunkManager().getChunkGenerator()
                .locateStructure(world, structures, BlockPos.ORIGIN, 4, false);
        if (found == null || !AtlasMap.contains(found.getFirst())) {
            return Optional.empty();
        }
        BlockPos startPos = found.getFirst();
        var chunk = world.getChunk(startPos.getX() >> 4, startPos.getZ() >> 4);
        var start = world.getStructureAccessor().getStructureStart(
                ChunkSectionPos.from(chunk.getPos(), 0), entry.get().value(), chunk);
        if (start == null || !start.hasChildren() || !(start.getChildren().getFirst() instanceof PoolStructurePiece piece)) {
            return Optional.empty();
        }
        BlockPos entrance = piece.getPos().add(waypoint.entrance().rotate(piece.getRotation()));
        return Optional.of(entrance).filter(AtlasMap::contains);
    }
}
