package uk.blazestone.chemistrymod.subvoxel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;

@EventBusSubscriber(modid = ChemistryMod.MODID)
public class SubvoxelSimulator {
	public static final HashMap<ResourceKey<Level>, ArrayList<ChunkPos>> LOADED_CHUNKS = new HashMap<>();
	private static final HashSet<ChunkPos> DIRTY_CHUNKS = new HashSet<>();
	private static final Random RANDOM = new Random();
	private static final int[][] INDEX_CHOICES = new int[][] {
			{0, 1, 4, 5}, {0, 1, 5, 4},
			{0, 4, 1, 5}, {0, 4, 5, 1},
			{0, 5, 1, 4}, {0, 5, 4, 1},
			{1, 0, 4, 5}, {1, 0, 5, 4},
			{1, 4, 0, 5}, {1, 4, 5, 0},
			{1, 5, 0, 4}, {1, 5, 4, 0},
			{4, 0, 1, 5}, {4, 0, 5, 1},
			{4, 1, 0, 5}, {4, 1, 5, 0},
			{4, 5, 0, 1}, {4, 5, 1, 0},
			{5, 0, 1, 4}, {5, 0, 4, 1},
			{5, 1, 0, 4}, {5, 1, 4, 0},
			{5, 4, 0, 1}, {5, 4, 1, 0}
	};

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
		int y = nodePos.getY() + verticalChunkIndex * VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK;
		BlockState blockState = null;
		Level level = chunk.getLevel();
		BlockPos blockPos = null;
		ChunkPos chunkPos;
		if (nodePos.getX() >= 0 && nodePos.getZ() >= 0 && nodePos.getX() < VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK && nodePos.getZ() < VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK) {
			blockPos = new BlockPos(Math.floorDiv(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL), y / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL + chunk.getMinBuildHeight(), Math.floorDiv(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL));
			blockState = chunk.getBlockState(blockPos);
			chunkPos = chunk.getPos();
		}
		else {
			int chunkX = chunk.getPos().x + Math.floorDiv(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK);
			int chunkZ = chunk.getPos().z + Math.floorDiv(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK);
			chunkPos = new ChunkPos(chunkX, chunkZ);
			LevelChunk offsetChunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
			if (offsetChunk != null) {
				blockPos = new BlockPos(nodePos.getX() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL & 15, y / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL + chunk.getMinBuildHeight(), nodePos.getZ() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL & 15);
				blockState = offsetChunk.getBlockState(blockPos);
			}
		}
		if (blockState == null || blockState.isAir()) {
			return true;
		}
		BlockPos worldBlockPos = blockPos.offset(chunkPos.x * 16, 0, chunkPos.z * 16);
		if (blockState.isCollisionShapeFullBlock(level, worldBlockPos)) {
			return false;
		}
		double startX = Math.floorMod(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL) * VerticalSubvoxelChunk.VOXELS_PER_SUBVOXEL;
		double startY = (nodePos.getY() % VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL) * VerticalSubvoxelChunk.VOXELS_PER_SUBVOXEL;
		double startZ = Math.floorMod(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL) * VerticalSubvoxelChunk.VOXELS_PER_SUBVOXEL;
		return !Shapes.joinIsNotEmpty(blockState.getCollisionShape(level, worldBlockPos), Shapes.create(startX, startY, startZ, startX + VerticalSubvoxelChunk.VOXELS_PER_SUBVOXEL, startY + VerticalSubvoxelChunk.VOXELS_PER_SUBVOXEL, startZ + VerticalSubvoxelChunk.VOXELS_PER_SUBVOXEL), BooleanOp.AND);
	}

	private static void setNode(BlockPos nodePos, SVONode node, VerticalSubvoxelChunk[] subvoxelChunks, int verticalChunkIndex, LevelChunk chunk) {
		int y = nodePos.getY() + verticalChunkIndex * VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK;
		if (nodePos.getX() >= 0 && nodePos.getZ() >= 0 && nodePos.getX() < VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK && nodePos.getZ() < VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK) {
			subvoxelChunks[y / VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK].setNode(nodePos.getX(), y % VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK, nodePos.getZ(), node);
		}
		else {
			int chunkX = chunk.getPos().x + Math.floorDiv(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK);
			int chunkZ = chunk.getPos().z + Math.floorDiv(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK);
			LevelChunk offsetChunk = chunk.getLevel().getChunkSource().getChunkNow(chunkX, chunkZ);
			if (offsetChunk == null) {
				return;
			}
			if (!offsetChunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				offsetChunk.setData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE, new SubvoxelChunk((chunk.getHeight() + 15) / 16));
			}
			SubvoxelChunk subvoxelChunk = offsetChunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			subvoxelChunk.getVerticalChunks()[y / VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK].setNode(Math.floorMod(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK), y % VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK, Math.floorMod(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK), node);
			DIRTY_CHUNKS.add(offsetChunk.getPos());
		}
	}

	private static SVONode getNode(BlockPos nodePos, VerticalSubvoxelChunk[] subvoxelChunks, int verticalChunkIndex, LevelChunk chunk) {
		int y = nodePos.getY() + verticalChunkIndex * VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK;
		if (nodePos.getX() >= 0 && nodePos.getZ() >= 0 && nodePos.getX() < VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK && nodePos.getZ() < VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK) {
			return subvoxelChunks[y / VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK].getNode(nodePos.getX(), y % VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK, nodePos.getZ());
		}
		else {
			int chunkX = chunk.getPos().x + Math.floorDiv(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK);
			int chunkZ = chunk.getPos().z + Math.floorDiv(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK);
			LevelChunk offsetChunk = chunk.getLevel().getChunkSource().getChunkNow(chunkX, chunkZ);
			if (offsetChunk == null || !offsetChunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				return null;
			}
			SubvoxelChunk subvoxelChunk = offsetChunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			return subvoxelChunk.getVerticalChunks()[y / VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK].getNode(Math.floorMod(nodePos.getX(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK), y % VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK, Math.floorMod(nodePos.getZ(), VerticalSubvoxelChunk.SUBVOXELS_PER_CHUNK));
		}
	}

	private static BlockPos getRandomSide(BlockPos blockPos, VerticalSubvoxelChunk[] subvoxelChunks, int verticalChunkIndex, LevelChunk chunk) {
		ArrayList<BlockPos> emptyPositions = new ArrayList<>();
		BlockPos northPos = blockPos.north();
		if (isEmpty(northPos, verticalChunkIndex, chunk)) {
			SVONode northNode = getNode(northPos, subvoxelChunks, verticalChunkIndex, chunk);
			if (northNode == null || northNode.isLeafNode() && northNode.getFirstChildIndex() != 1) {
				emptyPositions.add(northPos);
			}
		}
		BlockPos southPos = blockPos.south();
		if (isEmpty(southPos, verticalChunkIndex, chunk)) {
			SVONode southNode = getNode(southPos, subvoxelChunks, verticalChunkIndex, chunk);
			if (southNode == null || southNode.isLeafNode() && southNode.getFirstChildIndex() != 1) {
				emptyPositions.add(southPos);
			}
		}
		BlockPos eastPos = blockPos.east();
		if (isEmpty(eastPos, verticalChunkIndex, chunk)) {
			SVONode eastNode = getNode(eastPos, subvoxelChunks, verticalChunkIndex, chunk);
			if (eastNode == null || eastNode.isLeafNode() && eastNode.getFirstChildIndex() != 1) {
				emptyPositions.add(eastPos);
			}
		}
		BlockPos westPos = blockPos.west();
		if (isEmpty(westPos, verticalChunkIndex, chunk)) {
			SVONode westNode = getNode(westPos, subvoxelChunks, verticalChunkIndex, chunk);
			if (westNode == null || westNode.isLeafNode() && westNode.getFirstChildIndex() != 1) {
				emptyPositions.add(westPos);
			}
		}
		return emptyPositions.isEmpty() ? null : emptyPositions.get((int) Math.floor(Math.random() * emptyPositions.size()));
	}

	private static boolean simulateNode(VerticalSubvoxelChunk[] verticalChunks, int verticalChunkIndex, BlockPos nodePos, SVONode node, LevelChunk chunk, int depth) {
		if (node == null || !node.isActive()) {
			return false;
		}
		boolean changed = false;
		if (depth == 0) {
			if (node.getFirstChildIndex() == 0) {
				return false;
			}
			VerticalSubvoxelChunk verticalChunk = verticalChunks[verticalChunkIndex];
			if (nodePos.getY() != 0 || verticalChunkIndex > 0) {
				BlockPos belowPos = nodePos.below();
				SVONode belowNode = getNode(belowPos, verticalChunks, verticalChunkIndex, chunk);
				BlockPos newPos;
				if ((belowNode == null || belowNode.isLeafNode() && belowNode.getFirstChildIndex() != 1) && isEmpty(belowPos, verticalChunkIndex, chunk)) {
					newPos = belowPos;
				}
				else {
					newPos = getRandomSide(belowPos, verticalChunks, verticalChunkIndex, chunk);
				}
				if (newPos == null) {
					newPos = getRandomSide(nodePos, verticalChunks, verticalChunkIndex, chunk);
				}
				if (newPos != null) {
					setNode(newPos, node, verticalChunks, verticalChunkIndex, chunk);
					SVONode newNode = new SVONode();
					newNode.setLeafNode(true);
					newNode.setFirstChildIndex(0);
					verticalChunk.setNode(nodePos, newNode);
					changed = true;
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
							if (x == 0 && y == 0 && z == 0) {
								continue;
							}
							BlockPos adjacentPos = nodePos.offset(x, y, z);
							SVONode adjacentNode = getNode(adjacentPos, verticalChunks, verticalChunkIndex, chunk);
							if (adjacentNode != null && adjacentNode.getFirstChildIndex() == 1) {
								adjacentNode.setActive(true);
								setNode(adjacentPos, adjacentNode, verticalChunks, verticalChunkIndex, chunk);
							}
						}
					}
				}
			}
		}
		else {
			depth--;
			for (int y = 0; y < 2; y++) {
				int[] indices = INDEX_CHOICES[RANDOM.nextInt(INDEX_CHOICES.length)];
				for (int index : indices) {
					if (y == 1) {
						index |= 2;
					}
					SVONode childNode = verticalChunks[verticalChunkIndex].getChildNode(node, index);
					if (childNode.isLeafNode() && childNode.getFirstChildIndex() != 1) {
						continue;
					}
					int xOffset = (index & 1) == 1 ? 1 << depth : 0;
					int yOffset = y << depth;
					int zOffset = (index & 4) == 4 ? 1 << depth : 0;
					changed |= simulateNode(verticalChunks, verticalChunkIndex, nodePos.offset(xOffset, yOffset, zOffset), childNode, chunk, depth);
				}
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
			LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
			if (chunk == null || !chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				continue;
			}
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			VerticalSubvoxelChunk[] verticalChunks = subvoxelChunk.getVerticalChunks();
			int depth = VerticalSubvoxelChunk.MAX_DEPTH;
			boolean changed = false;
			for (int i = 0; i < verticalChunks.length; i++) {
				boolean chunkChanged = simulateNode(verticalChunks, i, new BlockPos(0, 0, 0), verticalChunks[i].getRootNode(), chunk, depth);
				verticalChunks[i].compact();
				if (chunkChanged) {
					changed = true;
					verticalChunks[i].setDirty(true);
				}
			}
			if (changed) {
				DIRTY_CHUNKS.add(chunkPos);
			}
		}
		for (ChunkPos chunkPos : DIRTY_CHUNKS) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
			if (chunk == null || !chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				continue;
			}
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			subvoxelChunk.updateAttachment(level, chunk);
		}
		DIRTY_CHUNKS.clear();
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
			BlockPos nodePos = new BlockPos((blockPos.getX() & 15) * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, (blockPos.getY() & 15) * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, (blockPos.getZ() & 15) * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL);
			SVONode node = verticalSubvoxelChunk.getNode(nodePos, 4);
			setActive(verticalSubvoxelChunk, node);
			subvoxelChunk.updateAttachment(level, chunk);
		}
	}

	private static void onBlockEvent(BlockEvent event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		BlockPos updatePos = event.getPos();
		setBlockActive(updatePos, level);
		for (Direction direction : Direction.values()) {
			setBlockActive(updatePos.relative(direction), level);
		}
	}

	@SubscribeEvent
	public static void onEntityPlaceBlock(BlockEvent.EntityPlaceEvent event) {
		onBlockEvent(event);
	}

	@SubscribeEvent
	public static void onBreakBlock(BlockEvent.BreakEvent event) {
		onBlockEvent(event);
	}
}
