package uk.blazestone.chemistrymod.subvoxel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;
import uk.blazestone.chemistrymod.network.SubvoxelChunkPayload;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;

import java.util.Arrays;

public class SubvoxelChunk {
	public static final Codec<SubvoxelChunk> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			VerticalSubvoxelChunk.CODEC.listOf().xmap((list) -> list.toArray(VerticalSubvoxelChunk[]::new), Arrays::asList).fieldOf("vertical_chunks").forGetter(SubvoxelChunk::getVerticalChunks)
	).apply(instance, SubvoxelChunk::new));

	public static final StreamCodec<ByteBuf, SubvoxelChunk> STREAM_CODEC = StreamCodec.composite(
			VerticalSubvoxelChunk.STREAM_CODEC.apply(ByteBufCodecs.list()).map((list) -> list.toArray(VerticalSubvoxelChunk[]::new), Arrays::asList), SubvoxelChunk::getVerticalChunks,
			SubvoxelChunk::new
	);

	private final VerticalSubvoxelChunk[] mVerticalChunks;

	public SubvoxelChunk(int verticalChunkCount) {
		mVerticalChunks = new VerticalSubvoxelChunk[verticalChunkCount];
		Arrays.setAll(mVerticalChunks, (index) -> new VerticalSubvoxelChunk());
	}

	public SubvoxelChunk(VerticalSubvoxelChunk[] verticalChunks) {
		mVerticalChunks = verticalChunks;
	}

	public VerticalSubvoxelChunk[] getVerticalChunks() {
		return mVerticalChunks;
	}

	public void updateAttachment(ServerLevel level, LevelChunk chunk) {
		chunk.setData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE, this);
		chunk.setUnsaved(true);
		PacketDistributor.sendToPlayersTrackingChunk(level, chunk.getPos(), new SubvoxelChunkPayload(this, chunk.getPos()));
	}
}
