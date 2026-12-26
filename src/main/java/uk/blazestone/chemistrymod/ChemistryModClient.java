package uk.blazestone.chemistrymod;

import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import uk.blazestone.chemistrymod.blockentity.renderer.BeakerBlockEntityRenderer;
import uk.blazestone.chemistrymod.client.item.ClientTestTubeItem;
import uk.blazestone.chemistrymod.client.item.ClientThermometerItem;
import uk.blazestone.chemistrymod.datagen.ChemistryModItemModelProvider;
import uk.blazestone.chemistrymod.registry.ChemistryModBlockEntityTypes;

@EventBusSubscriber(modid = ChemistryMod.MODID, value = Dist.CLIENT)
public class ChemistryModClient {
	@SubscribeEvent
	public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get(), (context) -> new BeakerBlockEntityRenderer());
	}

	@SubscribeEvent
	public static void gatherData(GatherDataEvent event) {
		DataGenerator generator = event.getGenerator();
		PackOutput output = generator.getPackOutput();
		ExistingFileHelper existingFileHelper = event.getExistingFileHelper();

		generator.addProvider(event.includeClient(), new ChemistryModItemModelProvider(output, existingFileHelper));
	}

	@SubscribeEvent
	public static void onClientSetup(FMLClientSetupEvent event) {
		event.enqueueWork(() -> {
			ClientTestTubeItem.registerItemRenderProperties();
			ClientThermometerItem.registerItemRenderProperties();
		});
	}

	@SubscribeEvent
	public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
		ClientTestTubeItem.registerItemColors(event);
	}
}
