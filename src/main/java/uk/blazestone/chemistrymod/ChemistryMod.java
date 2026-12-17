package uk.blazestone.chemistrymod;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import uk.blazestone.chemistrymod.registry.*;

@Mod(ChemistryMod.MODID)
public class ChemistryMod {
	public static final String MODID = "chemistrymod";

	public ChemistryMod(IEventBus modEventBus) {
		ChemistryModBlocks.BLOCKS.register(modEventBus);
		ChemistryModBlockEntityTypes.BLOCK_ENTITY_TYPES.register(modEventBus);
		ChemistryModDataComponents.DATA_COMPONENTS.register(modEventBus);
		ChemistryModItems.ITEMS.register(modEventBus);
		ChemistryModCreativeModeTabs.CREATIVE_MODE_TABS.register(modEventBus);
	}
}
