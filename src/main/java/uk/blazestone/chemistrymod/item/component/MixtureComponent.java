package uk.blazestone.chemistrymod.item.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import uk.blazestone.chemistrymod.chemical.Mixture;

public record MixtureComponent(Mixture mixture) {
	public static final Codec<MixtureComponent> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Mixture.CODEC.fieldOf("mixture").forGetter(MixtureComponent::mixture)
	).apply(instance, MixtureComponent::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, MixtureComponent> STREAM_CODEC = StreamCodec.composite(
			Mixture.STREAM_CODEC, MixtureComponent::mixture,
			MixtureComponent::new
	);
}
