package uk.blazestone.chemistrymod.subvoxel;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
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
	private static final HashMap<ResourceKey<Level>, ArrayList<ChunkPos>> LOADED_CHUNKS = new HashMap<>();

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

	private static boolean simulateNode(VerticalSubvoxelChunk verticalChunk, SVONode node) {
		if (!node.isActive()) {
			return false;
		}
		if (node.isLeafNode()) {
			if (node.getFirstChildIndex() == 0) {
				return false;
			}
			SVONode nodeBelow = verticalChunk.getNodeBelow(node);
			if (nodeBelow == null) {
				return false;
			}
			nodeBelow.setLeafNode(true);
			nodeBelow.setFirstChildIndex(1);
			nodeBelow.setActive(true);
			SVONode nodeBelowParent = nodeBelow.getParentNode();
			verticalChunk.setChildNode(nodeBelowParent, nodeBelow.getIndex() - nodeBelowParent.getFirstChildIndex(), nodeBelow);
			SVONode newNode = new SVONode();
			newNode.setLeafNode(true);
			newNode.setFirstChildIndex(0);
			verticalChunk.replaceNode(node, newNode);
			System.out.println("Moving down");
		}
		else if (node.getFirstChildIndex() != -1) {
			for (int i = 0; i < 8; i++) {
				int index = node.getFirstChildIndex() + i;
				SVONode childNode = new SVONode();
				childNode.unpack(verticalChunk.getNodes()[index]);
				childNode.setIndex(index);
				childNode.setParentNode(node);
				simulateNode(verticalChunk, childNode);
			}
		}
		return true;
	}

	@SubscribeEvent
	public static void onLevelTick(LevelTickEvent.Post event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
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
			for (VerticalSubvoxelChunk verticalChunk : verticalChunks) {
				changed |= simulateNode(verticalChunk, verticalChunk.getRootNode());
			}
			if (changed) {
				subvoxelChunk.updateAttachment(level, chunk);
			}
		}
	}
}
