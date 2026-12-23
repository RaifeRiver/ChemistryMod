package uk.blazestone.chemistrymod.subvoxel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Arrays;
import java.util.stream.LongStream;

public class VerticalSubvoxelChunk {
	public static final Codec<VerticalSubvoxelChunk> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.LONG_STREAM.xmap(LongStream::toArray, Arrays::stream).fieldOf("nodes").forGetter(VerticalSubvoxelChunk::getNodes),
			Codec.INT.fieldOf("node_count").forGetter(VerticalSubvoxelChunk::getNodeCount)
	).apply(instance, VerticalSubvoxelChunk::new));

	public static final StreamCodec<ByteBuf, VerticalSubvoxelChunk> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()).map((list) -> list.stream().mapToLong(Long::longValue).toArray(), (array) -> Arrays.stream(array).boxed().toList()), VerticalSubvoxelChunk::getNodes,
			ByteBufCodecs.INT, VerticalSubvoxelChunk::getNodeCount,
			VerticalSubvoxelChunk::new
	);

	public static final int SUBVOXELS_PER_VOXEL = 4;
	public static final int SUBVOXELS_PER_CHUNK_LENGTH = SUBVOXELS_PER_VOXEL * 16;

	private long[] mNodes;
	private int mNodeCount;

	public VerticalSubvoxelChunk() {
		mNodes = new long[1];
		SVONode rootNode = new SVONode();
		rootNode.setFirstChildIndex(-1);
		mNodes[0] = rootNode.pack();
		mNodeCount = 1;
	}

	public VerticalSubvoxelChunk(long[] nodes, int nodeCount) {
		mNodes = nodes;
		mNodeCount = nodeCount;
	}

	public long[] getNodes() {
		return mNodes;
	}

	public int getNodeCount() {
		return mNodeCount;
	}

	public SVONode getRootNode() {
		SVONode node = new SVONode();
		node.unpack(mNodes[0]);
		return node;
	}

	public SVONode getChildNode(SVONode node, int x, int y, int z) {
		if (node.isLeafNode()) {
			return null;
		}
		if (node.getFirstChildIndex() == -1) {
			return null;
		}
		int index = node.getChildIndex(x, y, z);
		SVONode childNode = new SVONode();
		childNode.unpack(mNodes[index]);
		childNode.setParentNode(node);
		childNode.setIndex(index);
		return childNode;
	}

	public SVONode getChildNode(SVONode node, int index) {
		if (node.isLeafNode()) {
			return null;
		}
		if (node.getFirstChildIndex() == -1) {
			return null;
		}
		int absoluteIndex = node.getFirstChildIndex() + index;
		SVONode childNode = new SVONode();
		childNode.unpack(mNodes[absoluteIndex]);
		childNode.setParentNode(node);
		childNode.setIndex(absoluteIndex);
		return childNode;
	}

	public void setChildNode(SVONode parent, int childIndex, SVONode node) {
		if (parent.getFirstChildIndex() == -1) {
			if (mNodes.length < mNodeCount + 8) {
				mNodes = Arrays.copyOf(mNodes, Math.max(mNodeCount + 8, mNodes.length * 2));
			}
			parent.setFirstChildIndex(mNodeCount);
			mNodes[parent.getIndex()] = parent.pack();
			for (int i = 0; i < 8; i++) {
				SVONode childNode = new SVONode();
				childNode.setFirstChildIndex(-1);
				mNodes[mNodeCount++] = childNode.pack();
			}
		}
		childIndex += parent.getFirstChildIndex();
		node.setIndex(childIndex);
		mNodes[childIndex] = node.pack();
		if (node.isActive()) {
			while (parent != null) {
				parent.setActive(true);
				mNodes[parent.getIndex()] = parent.pack();
				parent = parent.getParentNode();
			}
		}
	}

	public void setNode(int x, int y, int z, SVONode node) {
		int depth = Integer.numberOfTrailingZeros(SUBVOXELS_PER_VOXEL * 16);
		int currentX = 0;
		int currentY = 0;
		int currentZ = 0;
		SVONode parentNode = getRootNode();
		while (depth > 1) {
			depth--;
			int newX = currentX | (1 << depth);
			int newY = currentY | (1 << depth);
			int newZ = currentZ | (1 << depth);
			int childX = 0;
			if (x >= newX) {
				childX = 1;
				currentX = newX;
			}
			int childY = 0;
			if (y >= newY) {
				childY = 1;
				currentY = newY;
			}
			int childZ = 0;
			if (z >= newZ) {
				childZ = 1;
				currentZ = newZ;
			}
			if (parentNode.getFirstChildIndex() == -1) {
				if (mNodes.length < mNodeCount + 8) {
					mNodes = Arrays.copyOf(mNodes, Math.max(mNodeCount + 8, mNodes.length * 2));
				}
				parentNode.setFirstChildIndex(mNodeCount);
				mNodes[parentNode.getIndex()] = parentNode.pack();
				for (int i = 0; i < 8; i++) {
					SVONode childNode = new SVONode();
					childNode.setFirstChildIndex(-1);
					mNodes[mNodeCount++] = childNode.pack();
				}
			}
			parentNode = getChildNode(parentNode, childX, childY, childZ);
		}
		setChildNode(parentNode, (currentX != x ? 1 : 0) | (currentY != y ? 2 : 0) | (currentZ != z ? 4 : 0), node);
		if (node.isActive()) {
			while (parentNode != null) {
				parentNode.setActive(true);
				mNodes[parentNode.getIndex()] = parentNode.pack();
				parentNode = parentNode.getParentNode();
			}
		}
	}

	public void setNode(BlockPos pos, SVONode node) {
		setNode(pos.getX(), pos.getY(), pos.getZ(), node);
	}

	public BlockPos getNodePos(SVONode node) {
		int depth = 0;
		int x = 0;
		int y = 0;
		int z = 0;
		SVONode parentNode = node;
		while (parentNode != null && parentNode.getParentNode() != null) {
			SVONode parentParentNode = parentNode.getParentNode();
			int relativePosition = parentNode.getIndex() - parentParentNode.getFirstChildIndex();
			x |= (relativePosition & 1) == 1 ? 1 << depth : 0;
			y |= (relativePosition >> 1 & 1) == 1 ? 1 << depth : 0;
			z |= (relativePosition >> 2 & 1) == 1 ? 1 << depth : 0;
			parentNode = parentParentNode;
			depth++;
		}
		int targetDepth = Integer.numberOfTrailingZeros(SUBVOXELS_PER_VOXEL * 16);
		if (depth < targetDepth) {
			x <<= targetDepth - depth;
			y <<= targetDepth - depth;
			z <<= targetDepth - depth;
		}
		return new BlockPos(x, y, z);
	}

	public SVONode getNode(int x, int y, int z, int targetDepth) {
		int currentX = 0;
		int currentY = 0;
		int currentZ = 0;
		SVONode childNode = getRootNode();
		int depth = Integer.numberOfTrailingZeros(SUBVOXELS_PER_VOXEL * 16);
		while (depth > targetDepth) {
			depth--;
			int newX = currentX | (1 << depth);
			int newY = currentY | (1 << depth);
			int newZ = currentZ | (1 << depth);
			int childX = 0;
			if (x >= newX) {
				childX = 1;
				currentX = newX;
			}
			int childY = 0;
			if (y >= newY) {
				childY = 1;
				currentY = newY;
			}
			int childZ = 0;
			if (z >= newZ) {
				childZ = 1;
				currentZ = newZ;
			}
			childNode = getChildNode(childNode, childX, childY, childZ);
			if (childNode == null) {
				return null;
			}
		}
		if (depth == 0) {
			childNode.setLeafNode(true);
		}
		return childNode;
	}

	public SVONode getNode(int x, int y, int z) {
		return getNode(x, y, z, 0);
	}

	public SVONode getNode(BlockPos pos, int targetDepth) {
		return getNode(pos.getX(), pos.getY(), pos.getZ(), targetDepth);
	}

	public SVONode getNode(BlockPos pos) {
		return getNode(pos, 0);
	}

	public void updateNode(SVONode node) {
		mNodes[node.getIndex()] = node.pack();
		if (node.isActive()) {
			SVONode parentNode = node.getParentNode();
			while (parentNode != null) {
				parentNode.setActive(true);
				mNodes[parentNode.getIndex()] = parentNode.pack();
				parentNode = parentNode.getParentNode();
			}
		}
	}
}
