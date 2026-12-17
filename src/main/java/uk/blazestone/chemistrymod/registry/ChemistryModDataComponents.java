package uk.blazestone.chemistrymod.registry;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.item.component.ElementComponent;

public class ChemistryModDataComponents {
	public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ChemistryMod.MODID);

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<ElementComponent>> ELEMENT_DATA_COMPONENT = DATA_COMPONENTS.registerComponentType("element", (builder) -> builder.persistent(ElementComponent.CODEC).networkSynchronized(ElementComponent.STREAM_CODEC));
}
