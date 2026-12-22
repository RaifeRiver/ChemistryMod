package uk.blazestone.chemistrymod.subvoxel;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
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

	private static boolean simulateNode(VerticalSubvoxelChunk[] verticalChunks, int verticalChunkIndex, SVONode node, LevelChunk chunk) {
		if (!node.isActive()) {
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
					BlockState belowBlockState = chunk.getBlockState(new BlockPos(nodePos.getX() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, verticalChunkIndex * 16 - 1 + chunk.getMinBuildHeight(), nodePos.getZ() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL));
					if (belowBlockState.isAir()) {
						VerticalSubvoxelChunk belowVerticalChunk = verticalChunks[verticalChunkIndex - 1];
						BlockPos belowPos = nodePos.atY(16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL - 1);
						SVONode belowNode = belowVerticalChunk.getNode(belowPos);
						if (belowNode.isLeafNode() && belowNode.getFirstChildIndex() != 1) {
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
			else {
				BlockPos belowPos = nodePos.below();
				SVONode belowNode = verticalChunk.getNode(belowPos);
				if (belowNode.isLeafNode() && belowNode.getFirstChildIndex() != 1) {
					boolean canFall = true;
					if (belowPos.getY() % VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL == VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL - 1) {
						BlockState belowBlockState = chunk.getBlockState(new BlockPos(belowPos.getX() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, verticalChunkIndex * 16 + belowPos.getY() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL + chunk.getMinBuildHeight(), belowPos.getZ() / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL));
						if (!belowBlockState.isAir()) {
							canFall = false;
						}
					}
					if (canFall) {
						verticalChunk.setNode(belowPos, node);
						SVONode newNode = new SVONode();
						newNode.setLeafNode(true);
						newNode.setFirstChildIndex(0);
						verticalChunk.setNode(nodePos, newNode);
						changed = true;
					}
				}
			}
		}
		else if (node.getFirstChildIndex() != -1) {
			for (int i = 0; i < 8; i++) {
				int index = node.getFirstChildIndex() + i;
				SVONode childNode = new SVONode();
				childNode.unpack(verticalChunk.getNodes()[index]);
				childNode.setIndex(index);
				childNode.setParentNode(node);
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
}
