package uk.blazestone.chemistrymod.registry;

import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.block.BeakerBlock;

@SuppressWarnings("unused")
public class ChemistryModBlocks {
	public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ChemistryMod.MODID);

	public static final DeferredBlock<Block> BEAKER_BLOCK = BLOCKS.registerBlock("beaker", BeakerBlock::new, Block.Properties.of().noOcclusion());
}
