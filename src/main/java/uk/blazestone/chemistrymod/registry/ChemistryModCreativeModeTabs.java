package uk.blazestone.chemistrymod.registry;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.item.component.ElementComponent;

import java.util.Optional;
import java.util.function.Supplier;

@SuppressWarnings("unused")
public class ChemistryModCreativeModeTabs {
	public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ChemistryMod.MODID);

	public static final Supplier<CreativeModeTab> CREATIVE_MODE_TAB = CREATIVE_MODE_TABS.register("creative_mode_tab", () -> CreativeModeTab.builder().displayItems((displayParameters, output) -> {
		output.accept(ChemistryModItems.TEST_TUBE_ITEM.toStack());
		displayParameters.holders().lookup(ChemistryModRegistries.ELEMENT_REGISTRY_KEY).ifPresent((registryLookup) -> registryLookup.listElements().forEachOrdered((element) -> {
			ItemStack itemStack = ChemistryModItems.TEST_TUBE_ITEM.toStack();
			ElementComponent elementComponent = new ElementComponent(Optional.of(element.getDelegate()), 0.1f);
			itemStack.applyComponents(DataComponentPatch.builder().set(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT.get(), elementComponent).build());
			output.accept(itemStack);
		}));
	}).title(Component.translatable("itemGroup." + ChemistryMod.MODID + ".creative_mode_tab")).icon(ChemistryModItems.TEST_TUBE_ITEM::toStack).build());
}
