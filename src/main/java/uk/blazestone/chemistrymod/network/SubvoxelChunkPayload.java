package uk.blazestone.chemistrymod.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.client.render.SubvoxelRenderer;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelChunk;

public record SubvoxelChunkPayload(SubvoxelChunk subvoxelChunk, ChunkPos chunkPos) implements CustomPacketPayload {
	public static final Type<SubvoxelChunkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "subvoxel_chunk"));

	public static final StreamCodec<ByteBuf, SubvoxelChunkPayload> STREAM_CODEC = StreamCodec.composite(
			SubvoxelChunk.STREAM_CODEC, SubvoxelChunkPayload::subvoxelChunk,
			ByteBufCodecs.VAR_LONG.map(ChunkPos::new, ChunkPos::toLong), SubvoxelChunkPayload::chunkPos,
			SubvoxelChunkPayload::new
	);

	@Override
	public @NotNull Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handlePayload(IPayloadContext payloadContext) {
		Level level = payloadContext.player().level();
		level.getChunk(chunkPos.x, chunkPos.z).setData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE, subvoxelChunk);
		SubvoxelRenderer.SUBVOXEL_MESHES.computeIfPresent(chunkPos, (key, value) -> {
			for (int i = 0; i < value.length; i++) {
				if (value[i] != null) {
					value[i].generateMesh(subvoxelChunk.getVerticalChunks()[i]);
				}
			}
			return value;
		});
	}
}
