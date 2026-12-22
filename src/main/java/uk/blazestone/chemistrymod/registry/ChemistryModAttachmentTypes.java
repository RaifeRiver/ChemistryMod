package uk.blazestone.chemistrymod.registry;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelChunk;

import java.util.function.Supplier;

public class ChemistryModAttachmentTypes {
	public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ChemistryMod.MODID);

	public static final Supplier<AttachmentType<SubvoxelChunk>> SUBVOXEL_CHUNK_ATTACHMENT_TYPE = ATTACHMENT_TYPES.register("subvoxel", () -> AttachmentType.builder((holder) -> (SubvoxelChunk) null).serialize(SubvoxelChunk.CODEC).build());
}
