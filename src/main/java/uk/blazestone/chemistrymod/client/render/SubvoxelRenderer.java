package uk.blazestone.chemistrymod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;
import uk.blazestone.chemistrymod.subvoxel.SVONode;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelChunk;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

import java.util.ArrayList;
import java.util.HashMap;

@EventBusSubscriber(modid = ChemistryMod.MODID, value = Dist.CLIENT)
@OnlyIn(Dist.CLIENT)
public class SubvoxelRenderer {
	public static final HashMap<ResourceKey<Level>, ArrayList<ChunkPos>> LOADED_CHUNKS = new HashMap<>();

	@SubscribeEvent
	public static void onChunkLoad(ChunkEvent.Load event) {
		if (!(event.getLevel() instanceof ClientLevel level)) {
			return;
		}
		LOADED_CHUNKS.computeIfAbsent(level.dimension(), (key) -> new ArrayList<>()).add(event.getChunk().getPos());
	}

	@SubscribeEvent
	public static void onChunkUnload(ChunkEvent.Unload event) {
		if (!(event.getLevel() instanceof ClientLevel level)) {
			return;
		}
		LOADED_CHUNKS.computeIfPresent(level.dimension(), (key, value) -> {
			value.remove(event.getChunk().getPos());
			return value.isEmpty() ? null : value;
		});
	}

	private static void renderNode(int depth, int x, int y, int z, PoseStack poseStack, VertexConsumer vertexConsumer, VerticalSubvoxelChunk subvoxelChunk, SVONode node) {
		if (!node.isLeafNode()) {
			if (node.getFirstChildIndex() != -1) {
				depth--;
				for (int i = 0; i < 8; i++) {
					renderNode(depth, x + ((i & 1) << depth), y + ((i & 2) >> 1 << depth), z + ((i & 4) >> 2 << depth), poseStack, vertexConsumer, subvoxelChunk, subvoxelChunk.getChildNode(node, i));
				}
			}
		}
		else {
			if (node.getFirstChildIndex() == 1) {
				float renderScale = 1.0f / VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL;
				float scaledX = x * renderScale;
				float scaledY = y * renderScale;
				float scaledZ = z * renderScale;
				LevelRenderer.addChainedFilledBoxVertices(poseStack, vertexConsumer, scaledX, scaledY, scaledZ, scaledX + renderScale, scaledY + renderScale, scaledZ + renderScale, 1.0f, 0.0f, 1.0f, 0.5f);
			}
		}
	}

	@SubscribeEvent
	public static void renderLevelStage(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
			return;
		}
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
		VertexConsumer vertexConsumer = bufferSource.getBuffer(RenderType.DEBUG_FILLED_BOX);
		PoseStack poseStack = event.getPoseStack();
		poseStack.pushPose();
		Vec3 cameraPosition = event.getCamera().getPosition();
		poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
		for (ChunkPos chunkPos : LOADED_CHUNKS.get(level.dimension())) {
			LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
			if (!chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				continue;
			}
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			VerticalSubvoxelChunk[] verticalSubvoxelChunks = subvoxelChunk.getVerticalChunks();
			for (int i = 0; i < verticalSubvoxelChunks.length; i++) {
				VerticalSubvoxelChunk verticalSubvoxelChunk = verticalSubvoxelChunks[i];
				renderNode(Integer.numberOfTrailingZeros(VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL * 16) + 1, chunkPos.x * 16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, (i * 16 + chunk.getMinBuildHeight()) * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, chunkPos.z * 16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL, poseStack, vertexConsumer, verticalSubvoxelChunk, verticalSubvoxelChunk.getRootNode());
			}
		}
		poseStack.popPose();
		bufferSource.endBatch(RenderType.DEBUG_FILLED_BOX);
	}
}
