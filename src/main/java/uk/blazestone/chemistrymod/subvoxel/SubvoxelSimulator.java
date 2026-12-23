package uk.blazestone.chemistrymod.subvoxel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;

import java.util.ArrayList;
import java.util.HashMap;

@EventBusSubscriber(modid = ChemistryMod.MODID)
public class SubvoxelSimulator {
	public static final HashMap<ResourceKey<Level>, ArrayList<ChunkPos>> LOADED_CHUNKS = new HashMap<>();

	@SubscribeEvent
	public static void onChunkLoad(ChunkEvent.Load event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		LOADED_CHUNKS.computeIfAbsent(level.dimension(), (key) -> new ArrayList<>()).add(event.getChunk().getPos());
	}

	@SubscribeEvent
	public static void onChunkUnload(ChunkEvent.Unload event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		LOADED_CHUNKS.computeIfPresent(level.dimension(), (key, value) -> {
			value.remove(event.getChunk().getPos());
			return value.isEmpty() ? null : value;
		});
	}

	private static boolean isEmpty(BlockPos nodePos, int verticalChunkIndex, LevelChunk chunk) {
		BlockState blockState = chunk.getBlockState(new BlockPos(nodePos.getX() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, nodePos.getY() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL + verticalChunkIndex * 16 + chunk.getMinBuildHeight(), nodePos.getZ() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL));
		return blockState.isAir();
	}

	private static BlockPos getRandomSide(BlockPos blockPos, VerticalSubvoxelChunk subvoxelChunk, int verticalChunkIndex, LevelChunk chunk) {
		ArrayList<BlockPos> emptyPositions = new ArrayList<>();
		BlockPos northPos = blockPos.north();
		if (isEmpty(northPos, verticalChunkIndex, chunk)) {
			SVONode northNode = subvoxelChunk.getNode(northPos);
			if (northNode == null || northNode.isLeafNode() && northNode.getFirstChildIndex() != 1) {
				emptyPositions.add(northPos);
			}
		}
		BlockPos southPos = blockPos.south();
		if (isEmpty(southPos, verticalChunkIndex, chunk)) {
			SVONode southNode = subvoxelChunk.getNode(southPos);
			if (southNode == null || southNode.isLeafNode() && southNode.getFirstChildIndex() != 1) {
				emptyPositions.add(southPos);
			}
		}
		BlockPos eastPos = blockPos.east();
		if (isEmpty(eastPos, verticalChunkIndex, chunk)) {
			SVONode eastNode = subvoxelChunk.getNode(eastPos);
			if (eastNode == null || eastNode.isLeafNode() && eastNode.getFirstChildIndex() != 1) {
				emptyPositions.add(eastPos);
			}
		}
		BlockPos westPos = blockPos.west();
		if (isEmpty(westPos, verticalChunkIndex, chunk)) {
			SVONode westNode = subvoxelChunk.getNode(westPos);
			if (westNode == null || westNode.isLeafNode() && westNode.getFirstChildIndex() != 1) {
				emptyPositions.add(westPos);
			}
		}
		return emptyPositions.isEmpty() ? null : emptyPositions.get((int) Math.floor(Math.random() * emptyPositions.size()));
	}

	private static boolean simulateNode(VerticalSubvoxelChunk[] verticalChunks, int verticalChunkIndex, SVONode node, LevelChunk chunk) {
		if (node == null || !node.isActive()) {
			return false;
		}
		VerticalSubvoxelChunk verticalChunk = verticalChunks[verticalChunkIndex];
		boolean changed = false;
		if (node.isLeafNode()) {
			if (node.getFirstChildIndex() == 0) {
				return false;
			}
			BlockPos nodePos = verticalChunk.getNodePos(node);
			if (nodePos.getY() == 0) {
				if (verticalChunkIndex > 0) {
					if (isEmpty(nodePos.below(), verticalChunkIndex, chunk)) {
						VerticalSubvoxelChunk belowVerticalChunk = verticalChunks[verticalChunkIndex - 1];
						BlockPos belowPos = nodePos.atY(16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL - 1);
						SVONode belowNode = belowVerticalChunk.getNode(belowPos);
						if (belowNode == null || belowNode.isLeafNode() && belowNode.getFirstChildIndex() != 1) {
							belowVerticalChunk.setNode(belowPos, node);
							SVONode newNode = new SVONode();
							newNode.setLeafNode(true);
							newNode.setFirstChildIndex(0);
							verticalChunk.setNode(nodePos, newNode);
							changed = true;
						}
						else {
							belowPos = getRandomSide(nodePos.atY(16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL - 1), belowVerticalChunk, verticalChunkIndex, chunk);
							if (belowPos != null) {
								belowVerticalChunk.setNode(belowPos, node);
								SVONode newNode = new SVONode();
								newNode.setLeafNode(true);
								newNode.setFirstChildIndex(0);
								verticalChunk.setNode(nodePos, newNode);
								changed = true;
							}
						}
					}
				}
			}
			else {
				BlockPos belowPos = nodePos.below();
				SVONode belowNode = verticalChunk.getNode(belowPos);
				if (belowNode == null || belowNode.isLeafNode() && belowNode.getFirstChildIndex() != 1) {
					if (isEmpty(belowPos, verticalChunkIndex, chunk)) {
						verticalChunk.setNode(belowPos, node);
						SVONode newNode = new SVONode();
						newNode.setLeafNode(true);
						newNode.setFirstChildIndex(0);
						verticalChunk.setNode(nodePos, newNode);
						changed = true;
					}
				}
				else {
					belowPos = getRandomSide(nodePos.below(), verticalChunk, verticalChunkIndex, chunk);
					if (belowPos != null) {
						verticalChunk.setNode(belowPos, node);
						SVONode newNode = new SVONode();
						newNode.setLeafNode(true);
						newNode.setFirstChildIndex(0);
						verticalChunk.setNode(nodePos, newNode);
						changed = true;
					}
				}
			}
			if (!changed) {
				node.setActive(false);
				verticalChunk.setNode(nodePos, node);
			}
			else {
				for (int x = -1; x <= 1; x++) {
					for (int y = -1; y <= 1; y++) {
						for (int z = -1; z <= 1; z++) {
							if (x == 0 && y == 0 && z == 0){
								continue;
							}
							SVONode adjacentNode = verticalChunk.getNode(nodePos.offset(x, y, z));
							if (adjacentNode != null && adjacentNode.getFirstChildIndex() == 1) {
								adjacentNode.setActive(true);
								verticalChunk.updateNode(adjacentNode);
							}
						}
					}
				}
			}
		}
		else if (node.getFirstChildIndex() != -1) {
			for (int i = 0; i < 8; i++) {
				SVONode childNode = verticalChunks[verticalChunkIndex].getChildNode(node, i);
				changed |= simulateNode(verticalChunks, verticalChunkIndex, childNode, chunk);
			}
		}
		return changed;
	}

	@SubscribeEvent
	public static void onLevelTick(LevelTickEvent.Post event) {
		if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) {
			return;
		}
		ArrayList<ChunkPos> loadedChunks = LOADED_CHUNKS.get(level.dimension());
		if (loadedChunks == null) {
			return;
		}
		for (ChunkPos chunkPos : loadedChunks) {
			LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
			if (!chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				continue;
			}
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			VerticalSubvoxelChunk[] verticalChunks = subvoxelChunk.getVerticalChunks();
			boolean changed = false;
			for (int i = 0; i < verticalChunks.length; i++) {
				changed |= simulateNode(verticalChunks, i, verticalChunks[i].getRootNode(), chunk);
			}
			if (changed) {
				subvoxelChunk.updateAttachment(level, chunk);
			}
		}
	}

	private static void setActive(VerticalSubvoxelChunk verticalChunk, SVONode node) {
		if (node == null) {
			return;
		}
		node.setActive(true);
		verticalChunk.updateNode(node);
		if (!node.isLeafNode() && node.getFirstChildIndex() != -1) {
			for (int i = 0; i < 8; i++) {
				SVONode childNode = verticalChunk.getChildNode(node, i);
				setActive(verticalChunk, childNode);
			}
		}
	}

	private static void setBlockActive(BlockPos blockPos, ServerLevel level) {
		LevelChunk chunk = level.getChunkAt(blockPos);
		if (chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			VerticalSubvoxelChunk verticalSubvoxelChunk = subvoxelChunk.getVerticalChunks()[(blockPos.getY() - chunk.getMinBuildHeight()) / 16];
			BlockPos nodePos = new BlockPos(blockPos.getX() % 16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, blockPos.getY() % 16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, blockPos.getZ() % 16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL);
			int depth = Integer.numberOfTrailingZeros(VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL);
			SVONode node = verticalSubvoxelChunk.getNode(nodePos, depth);
			setActive(verticalSubvoxelChunk, node);
			subvoxelChunk.updateAttachment(level, chunk);
		}
	}

	@SubscribeEvent
	public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		BlockPos updatePos = event.getPos();
		setBlockActive(updatePos, level);
		for (Direction direction : Direction.values()) {
			setBlockActive(updatePos.relative(direction), level);
		}
	}
}
