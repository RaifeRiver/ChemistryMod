package uk.blazestone.chemistrymod.registry;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.chemical.Element;

@EventBusSubscriber(modid = ChemistryMod.MODID)
@SuppressWarnings("unused")
public class ChemistryModRegistries {
	public static final ResourceKey<Registry<Element>> ELEMENT_REGISTRY_KEY = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "element"));
	public static final TagKey<Element> ELEMENT_TAG = TagKey.create(ELEMENT_REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "element"));
	public static final Codec<Holder<Element>> ELEMENT_HOLDER_CODEC = RegistryFixedCodec.create(ELEMENT_REGISTRY_KEY);

	@SubscribeEvent
	public static void registerDatapackRegistries(DataPackRegistryEvent.NewRegistry event) {
		event.dataPackRegistry(ELEMENT_REGISTRY_KEY, Element.CODEC, Element.CODEC);
	}
}
