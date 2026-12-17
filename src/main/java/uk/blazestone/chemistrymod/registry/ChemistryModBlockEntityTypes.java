package uk.blazestone.chemistrymod.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;

import java.util.function.Supplier;

@SuppressWarnings("DataFlowIssue")
public class ChemistryModBlockEntityTypes {
	public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ChemistryMod.MODID);

	public static final Supplier<BlockEntityType<BeakerBlockEntity>> BEAKER_BLOCK_ENTITY_TYPE = BLOCK_ENTITY_TYPES.register("beaker", () -> BlockEntityType.Builder.of(BeakerBlockEntity::new, ChemistryModBlocks.BEAKER_BLOCK.get()).build(null));
}
