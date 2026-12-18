package uk.blazestone.chemistrymod.blockentity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.chemical.Compound;
import uk.blazestone.chemistrymod.chemical.Mixture;

public class BeakerBlockEntityRenderer implements BlockEntityRenderer<BeakerBlockEntity> {
	private static final ResourceLocation WHITE_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

	private final ModelPart mChemicalModelPart;

	public BeakerBlockEntityRenderer() {
		MeshDefinition chemicalMesh = new MeshDefinition();
		chemicalMesh.getRoot().addOrReplaceChild("chemical", CubeListBuilder.create().texOffs(0, 0).addBox(0.0f, 0.0f, 0.0f, 8.0f, 10.0f, 8.0f), PartPose.ZERO);
		mChemicalModelPart = LayerDefinition.create(chemicalMesh, 16, 16).bakeRoot();
	}

	@Override
	public void render(@NotNull BeakerBlockEntity beakerBlockEntity, float partialTick, @NotNull PoseStack poseStack, @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
		Mixture mixture = beakerBlockEntity.getMixture();
		float volume = mixture.getVolume();
		if (volume == 0.0f) {
			return;
		}
		int colour = 0;
		for (Compound compound : mixture.compounds()) {
			colour ^= compound.elements().hashCode();
		}
		poseStack.pushPose();
		poseStack.translate(4.0f / 16.0f, 1.0f / 16.0f, 4.0f / 16.0f);
		poseStack.scale(1f, volume / 0.15625f, 1f);
		VertexConsumer vertexConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(WHITE_TEXTURE));
		mChemicalModelPart.render(poseStack, vertexConsumer, packedLight, packedOverlay, colour);
		poseStack.popPose();
	}
}
