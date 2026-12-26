package uk.blazestone.chemistrymod.client.item;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.item.component.MixtureComponent;
import uk.blazestone.chemistrymod.registry.ChemistryModDataComponents;
import uk.blazestone.chemistrymod.registry.ChemistryModItems;

public class ClientTestTubeItem {
	public static void registerItemRenderProperties() {
		ItemProperties.register(ChemistryModItems.TEST_TUBE_ITEM.get(), ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "fill_level"), (itemStack, level, entity, seed) -> {
			MixtureComponent mixtureComponent = itemStack.get(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT);
			if (mixtureComponent == null) {
				return 0.0f;
			}
			return Math.round(mixtureComponent.mixture().getTotalMoles() / 0.1f * 11.0f);
		});
	}

	public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
		event.register((itemStack, index) -> {
			if (index == 0) {
				MixtureComponent mixtureComponent = itemStack.get(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT);
				if (mixtureComponent != null) {
					return mixtureComponent.mixture().getRGBColour();
				}
				return 0x00FFFFFF;
			}
			return 0xFFFFFFFF;
		}, ChemistryModItems.TEST_TUBE_ITEM);
	}
}
