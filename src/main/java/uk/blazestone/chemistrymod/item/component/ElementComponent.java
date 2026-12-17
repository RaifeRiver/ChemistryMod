package uk.blazestone.chemistrymod.item.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import uk.blazestone.chemistrymod.element.Element;
import uk.blazestone.chemistrymod.registry.ChemistryModRegistries;

import java.util.Optional;

import static uk.blazestone.chemistrymod.registry.ChemistryModRegistries.ELEMENT_HOLDER_CODEC;

public record ElementComponent(Optional<Holder<Element>> element, float volume) {
	public static final Codec<ElementComponent> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			ELEMENT_HOLDER_CODEC.optionalFieldOf("element").forGetter(ElementComponent::element),
			Codec.FLOAT.fieldOf("volume").forGetter(ElementComponent::volume)
	).apply(instance, ElementComponent::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, ElementComponent> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.optional(ByteBufCodecs.holderRegistry(ChemistryModRegistries.ELEMENT_REGISTRY_KEY)), ElementComponent::element,
			ByteBufCodecs.FLOAT, ElementComponent::volume,
			ElementComponent::new
	);
}
