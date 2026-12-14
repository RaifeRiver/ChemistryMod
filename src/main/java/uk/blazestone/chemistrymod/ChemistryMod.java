package uk.blazestone.chemistrymod;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(ChemistryMod.MODID)
public class ChemistryMod {
	public static final String MODID = "chemistrymod";

	public ChemistryMod(IEventBus modEventBus) {
		modEventBus.addListener(this::commonSetup);
	}

	private void commonSetup(final FMLCommonSetupEvent event) {
		System.out.println("HELLO FROM COMMON SETUP");
	}
}
