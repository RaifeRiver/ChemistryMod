package uk.blazestone.chemistrymod;

import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("unused")
public class ChemistryModItems {
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChemistryMod.MODID);

	public static final DeferredItem<BlockItem> BEAKER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("beaker", ChemistryModBlocks.BEAKER_BLOCK);
}
