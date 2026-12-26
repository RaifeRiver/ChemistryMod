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
			Codec.INT.fieldOf("node_count").forGetter(VerticalSubvoxelChunk::getNodeCount),
			Codec.INT.fieldOf("unused_count").forGetter(VerticalSubvoxelChunk::getUnusedCount)
	).apply(instance, VerticalSubvoxelChunk::new));

	public static final StreamCodec<ByteBuf, VerticalSubvoxelChunk> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()).map((list) -> list.stream().mapToLong(Long::longValue).toArray(), (array) -> Arrays.stream(array).boxed().toList()), VerticalSubvoxelChunk::getNodes,
			ByteBufCodecs.INT, VerticalSubvoxelChunk::getNodeCount,
			ByteBufCodecs.INT, VerticalSubvoxelChunk::getUnusedCount,
			VerticalSubvoxelChunk::new
	);

	public static final int SUBVOXELS_PER_VOXEL = 4;
	public static final int SUBVOXELS_PER_CHUNK = SUBVOXELS_PER_VOXEL * 16;
	private static final int COMPACTION_THRESHOLD = 8192;
	public static final float VOXELS_PER_SUBVOXEL = 1.0f / SUBVOXELS_PER_VOXEL;
	public static final int MAX_DEPTH = Integer.numberOfLeadingZeros(SUBVOXELS_PER_CHUNK);

	private long[] mNodes;
	private int mNodeCount;
	private int mUnusedCount;
	private boolean mDirty;

	public VerticalSubvoxelChunk() {
		mNodes = new long[1];
		SVONode rootNode = new SVONode();
		rootNode.setFirstChildIndex(-1);
		mNodes[0] = rootNode.pack();
		mNodeCount = 1;
		mDirty = true;
	}

	public VerticalSubvoxelChunk(long[] nodes, int nodeCount, int unusedCount) {
		mNodes = nodes;
		mNodeCount = nodeCount;
		mUnusedCount = unusedCount;
		mDirty = true;
	}

	public long[] getNodes() {
		return mNodes;
	}

	public int getNodeCount() {
		return mNodeCount;
	}

	public int getUnusedCount() {
		return mUnusedCount;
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
			SVONode childNode = new SVONode();
			childNode.setLeafNode(true);
			childNode.setIndex(node.getIndex());
			childNode.setFirstChildIndex(node.getFirstChildIndex());
			childNode.setParentNode(node);
			childNode.setActive(node.isActive());
			return childNode;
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

	private void mergeNodes(SVONode parentNode) {
		SVONode tempNode = new SVONode();
		int firstChildIndex = parentNode.getFirstChildIndex();
		SVONode node = new SVONode();
		node.unpack(mNodes[firstChildIndex]);
		if (node.isActive()) {
			return;
		}
		for (int i = 1; i < 8; i++) {
			tempNode.unpack(mNodes[firstChildIndex + i]);
			if (tempNode.isActive() || !node.contentsEqual(tempNode)) {
				return;
			}
		}
		parentNode.setLeafNode(true);
		parentNode.setFirstChildIndex(node.getFirstChildIndex());
		parentNode.setActive(false);
		mNodes[parentNode.getIndex()] = parentNode.pack();
		mUnusedCount += 8;
		if (parentNode.getParentNode() != null) {
			mergeNodes(parentNode.getParentNode());
		}
	}

	public void setChildNode(SVONode parent, int childIndex, SVONode node) {
		int firstChildIndex = parent.getFirstChildIndex();
		boolean isLeafNode = parent.isLeafNode();
		if (parent.getFirstChildIndex() == -1 || isLeafNode) {
			if (mNodes.length < mNodeCount + 8) {
				mNodes = Arrays.copyOf(mNodes, Math.max(mNodeCount + 8, mNodes.length * 2));
			}
			parent.setFirstChildIndex(mNodeCount);
			parent.setLeafNode(false);
			mNodes[parent.getIndex()] = parent.pack();
			for (int i = 0; i < 8; i++) {
				SVONode childNode = new SVONode();
				childNode.setFirstChildIndex(firstChildIndex);
				childNode.setLeafNode(isLeafNode);
				childNode.setActive(parent.isActive() || node.isActive());
				mNodes[mNodeCount++] = childNode.pack();
			}
			firstChildIndex = parent.getFirstChildIndex();
		}
		int absoluteIndex = childIndex + firstChildIndex;
		node.setIndex(absoluteIndex);
		mNodes[absoluteIndex] = node.pack();
		if (node.isActive()) {
			SVONode currentNode = parent;
			while (currentNode != null) {
				currentNode.setActive(true);
				mNodes[currentNode.getIndex()] = currentNode.pack();
				currentNode = currentNode.getParentNode();
			}
		}
		else {
			mergeNodes(parent);
		}
	}

	public void setNode(int x, int y, int z, SVONode node) {
		int depth = MAX_DEPTH;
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
			boolean isLeafNode = parentNode.isLeafNode();
			if (isLeafNode || parentNode.getFirstChildIndex() == -1) {
				if (mNodes.length < mNodeCount + 8) {
					mNodes = Arrays.copyOf(mNodes, Math.max(mNodeCount + 8, mNodes.length * 2));
				}
				int firstChildIndex = -1;
				if (isLeafNode) {
					firstChildIndex = parentNode.getFirstChildIndex();
					parentNode.setLeafNode(false);
				}
				parentNode.setFirstChildIndex(mNodeCount);
				mNodes[parentNode.getIndex()] = parentNode.pack();
				for (int i = 0; i < 8; i++) {
					SVONode childNode = new SVONode();
					childNode.setFirstChildIndex(firstChildIndex);
					if (isLeafNode) {
						childNode.setLeafNode(true);
					}
					childNode.setActive(parentNode.isActive());
					mNodes[mNodeCount++] = childNode.pack();
				}
			}
			parentNode = getChildNode(parentNode, childX, childY, childZ);
		}
		setChildNode(parentNode, (currentX != x ? 1 : 0) | (currentY != y ? 2 : 0) | (currentZ != z ? 4 : 0), node);
	}

	public void setNode(BlockPos pos, SVONode node) {
		setNode(pos.getX(), pos.getY(), pos.getZ(), node);
	}

	public SVONode getNode(int x, int y, int z, int targetDepth) {
		int currentX = 0;
		int currentY = 0;
		int currentZ = 0;
		SVONode childNode = getRootNode();
		int depth = MAX_DEPTH;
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
			if (childNode.isLeafNode()) {
				return childNode;
			}
		}
		return childNode;
	}

	public SVONode getNode(int x, int y, int z) {
		return getNode(x, y, z, 0);
	}

	public SVONode getNode(BlockPos pos, int targetDepth) {
		return getNode(pos.getX(), pos.getY(), pos.getZ(), targetDepth);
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

	private int addCompactedNode(long[] newNodes, int newNodeCount, int nodeIndex, int[] indexMap, SVONode tempNode) {
		tempNode.unpack(mNodes[nodeIndex]);
		int newIndex = indexMap[nodeIndex];
		if (newIndex == -1) {
			newIndex = newNodeCount++;
		}
		if (tempNode.isLeafNode()) {
			newNodes[newIndex] = tempNode.pack();
		}
		else {
			int oldFirstIndex = tempNode.getFirstChildIndex();
			if (oldFirstIndex != -1) {
				int firstIndex = indexMap[oldFirstIndex];
				if (firstIndex == -1) {
					firstIndex = newNodeCount;
					indexMap[oldFirstIndex] = firstIndex;
					newNodeCount += 8;
				}
				tempNode.setFirstChildIndex(firstIndex);
				newNodes[newIndex] = tempNode.pack();
				for (int i = 0; i < 8; i++) {
					indexMap[oldFirstIndex + i] = firstIndex + i;
					newNodeCount = addCompactedNode(newNodes, newNodeCount, oldFirstIndex + i, indexMap, tempNode);
				}
			}
			else {
				newNodes[newIndex] = tempNode.pack();
			}
		}
		return newNodeCount;
	}

	public void compact() {
		if (mUnusedCount < COMPACTION_THRESHOLD) {
			return;
		}
		int usedCount = mNodeCount - mUnusedCount;
		long[] newNodes = new long[usedCount];
		int[] indexMap = new int[mNodeCount];
		Arrays.fill(indexMap, -1);
		SVONode tempNode = new SVONode();
		mNodeCount = addCompactedNode(newNodes, 0, 0, indexMap, tempNode);
		mNodes = newNodes;
		mUnusedCount = 0;
		mDirty = true;
	}

	public boolean isDirty() {
		return mDirty;
	}

	public void setDirty(boolean dirty) {
		mDirty = dirty;
	}
}
