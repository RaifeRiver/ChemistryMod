package uk.blazestone.chemistrymod.registry;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.item.component.MixtureComponent;

public class ChemistryModDataComponents {
	public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ChemistryMod.MODID);

	public static final DeferredHolder<DataComponentType<?>, DataComponentType<MixtureComponent>> MIXTURE_DATA_COMPONENT = DATA_COMPONENTS.registerComponentType("mixture", (builder) -> builder.persistent(MixtureComponent.CODEC).networkSynchronized(MixtureComponent.STREAM_CODEC));
}
