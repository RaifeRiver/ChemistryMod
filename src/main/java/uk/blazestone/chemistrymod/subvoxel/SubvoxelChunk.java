package uk.blazestone.chemistrymod.subvoxel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Arrays;

public class SubvoxelChunk {
	public static final Codec<SubvoxelChunk> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
		VerticalSubvoxelChunk.CODEC.listOf().xmap((list) -> list.toArray(VerticalSubvoxelChunk[]::new), Arrays::asList).fieldOf("vertical_chunks").forGetter(SubvoxelChunk::getVerticalChunks)
	).apply(instance, SubvoxelChunk::new));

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
}
