package uk.blazestone.chemistrymod;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.Holder;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import uk.blazestone.chemistrymod.blockentity.renderer.BeakerBlockEntityRenderer;
import uk.blazestone.chemistrymod.datagen.ChemistryModItemModelProvider;
import uk.blazestone.chemistrymod.element.Element;
import uk.blazestone.chemistrymod.item.component.ElementComponent;
import uk.blazestone.chemistrymod.registry.ChemistryModBlockEntityTypes;
import uk.blazestone.chemistrymod.registry.ChemistryModDataComponents;
import uk.blazestone.chemistrymod.registry.ChemistryModItems;

import java.util.Optional;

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
		event.enqueueWork(() -> ItemProperties.register(ChemistryModItems.TEST_TUBE_ITEM.get(), ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "fill_level"), (itemStack, level, entity, seed) -> {
			ElementComponent elementComponent = itemStack.get(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT);
			if (elementComponent == null) {
				return 0.0f;
			}
			return Math.round(elementComponent.volume() / 0.1f * 11.0f);
		}));
	}

	@SubscribeEvent
	public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
		event.register((itemStack, index) -> {
			if (index == 0) {
				ElementComponent elementComponent = itemStack.get(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT);
				if (elementComponent != null) {
					Optional<Holder<Element>> element = elementComponent.element();
					return element.map(elementHolder -> elementHolder.value().name().hashCode()).orElse(0x00FFFFFF);
				}
				return 0x00FFFFFF;
			}
			return 0xFFFFFFFF;
		}, ChemistryModItems.TEST_TUBE_ITEM);
	}
}
