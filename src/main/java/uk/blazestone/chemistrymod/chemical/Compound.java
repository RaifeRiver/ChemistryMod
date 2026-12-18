package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import uk.blazestone.chemistrymod.registry.ChemistryModRegistries;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

public record Compound(HolderSet<Element> elements, Bond[] bonds, float volume) {
	public static final Codec<Compound> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			RegistryCodecs.homogeneousList(ChemistryModRegistries.ELEMENT_REGISTRY_KEY).fieldOf("elements").forGetter(Compound::elements),
			Bond.CODEC.listOf().xmap((list) -> list.toArray(Bond[]::new), Arrays::asList).fieldOf("bonds").forGetter(Compound::bonds),
			Codec.FLOAT.fieldOf("volume").forGetter(Compound::volume)
	).apply(instance, Compound::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, Compound> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.holderSet(ChemistryModRegistries.ELEMENT_REGISTRY_KEY), Compound::elements,
			Bond.STREAM_CODEC.apply(ByteBufCodecs.list()).map((list) -> list.toArray(Bond[]::new), Arrays::asList), Compound::bonds,
			ByteBufCodecs.FLOAT, Compound::volume,
			Compound::new
	);

	public String getFormula() {
		StringBuilder formula = new StringBuilder();
		elements.stream().collect(Collectors.groupingBy((element) -> element.value().symbol(), Collectors.counting())).entrySet().stream().sorted(Map.Entry.comparingByKey()).forEachOrdered((element) -> {
			formula.append(element.getKey());
			if (element.getValue() > 1) {
				formula.append(element.getValue());
			}
		});
		return formula.toString();
	}

	public Compound withVolume(float v) {
		if (v == volume) {
			return this;
		}
		return new Compound(elements, bonds, v);
	}

	public Compound withVolumeChange(float change) {
		if (change == 0) {
			return this;
		}
		return withVolume(volume + change);
	}

	public boolean equalsIgnoreVolume(Compound other) {
		return other != null && elements.equals(other.elements) && Arrays.equals(bonds, other.bonds);
	}
}
