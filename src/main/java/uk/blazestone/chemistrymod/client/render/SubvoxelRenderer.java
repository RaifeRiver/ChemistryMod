package uk.blazestone.chemistrymod.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelChunk;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;

@EventBusSubscriber(modid = ChemistryMod.MODID, value = Dist.CLIENT)
@OnlyIn(Dist.CLIENT)
public class SubvoxelRenderer {
	public static final HashMap<ResourceKey<Level>, ArrayList<ChunkPos>> LOADED_CHUNKS = new HashMap<>();
	public static final HashMap<ChunkPos, SubvoxelMesh[]> SUBVOXEL_MESHES = new HashMap<>();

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
		SUBVOXEL_MESHES.computeIfPresent(event.getChunk().getPos(), (key, value) -> {
			for (SubvoxelMesh subvoxelMesh : value) {
				if (subvoxelMesh != null) {
					subvoxelMesh.close();
				}
			}
			return null;
		});
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event) {
		if (!(event.getLevel() instanceof ClientLevel level)) {
			return;
		}
		LOADED_CHUNKS.remove(level.dimension());
		for (SubvoxelMesh[] meshes : SUBVOXEL_MESHES.values()) {
			for (SubvoxelMesh mesh : meshes) {
				if (mesh != null) {
					mesh.close();
				}
			}
		}
		SUBVOXEL_MESHES.clear();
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
		ArrayList<ChunkPos> loadedChunks = LOADED_CHUNKS.get(level.dimension());
		if (loadedChunks == null) {
			return;
		}
		ProfilerFiller profiler = Minecraft.getInstance().getProfiler();
		profiler.push("chemistrymod:render_subvoxels");
		PoseStack poseStack = event.getPoseStack();
		poseStack.pushPose();
		Vec3 cameraPosition = event.getCamera().getPosition();
		poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
		RenderSystem.enableBlend();
		RenderSystem.depthMask(false);
		RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ZERO);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
		for (ChunkPos chunkPos : loadedChunks) {
			LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
			if (!chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
				continue;
			}
			SubvoxelMesh[] subvoxelMeshes = SUBVOXEL_MESHES.computeIfAbsent(chunkPos, (key) -> new SubvoxelMesh[(chunk.getHeight() + 15) / 16]);
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			VerticalSubvoxelChunk[] verticalSubvoxelChunks = subvoxelChunk.getVerticalChunks();
			for (int i = 0; i < verticalSubvoxelChunks.length; i++) {
				double x = chunkPos.x * 16.0;
				double y = i * 16.0 + chunk.getMinBuildHeight();
				double z = chunkPos.z * 16.0;
				AABB chunkAABB = new AABB(x, y, z, x + 16.0, y + 16.0, z + 16.0);
				if (!event.getFrustum().isVisible(chunkAABB)) {
					continue;
				}
				if (subvoxelMeshes[i] == null) {
					subvoxelMeshes[i] = new SubvoxelMesh();
					subvoxelMeshes[i].generateMesh(verticalSubvoxelChunks[i]);
				}
				VertexBuffer vertexBuffer = subvoxelMeshes[i].getVertexBuffer();
				if (vertexBuffer != null) {
					poseStack.pushPose();
					poseStack.translate(x, y, z);
					vertexBuffer.bind();
					vertexBuffer.drawWithShader(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose()), event.getProjectionMatrix(), Objects.requireNonNull(RenderSystem.getShader()));
					VertexBuffer.unbind();
					poseStack.popPose();
				}
			}
		}
		poseStack.popPose();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		profiler.pop();
	}
}
