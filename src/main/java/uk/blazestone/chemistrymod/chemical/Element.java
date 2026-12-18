package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record Element(String name, String symbol, int protonNumber, float massNumber) {
	public static final Codec<Element> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.STRING.fieldOf("name").forGetter(Element::name),
			Codec.STRING.fieldOf("symbol").forGetter(Element::symbol),
			Codec.INT.fieldOf("proton_number").validate((i) ->  i > 0 ? DataResult.success(i) : DataResult.error(() -> "Proton number must be greater than 0")).forGetter(Element::protonNumber),
			Codec.FLOAT.fieldOf("mass_number").validate((i) ->  i > 0 ? DataResult.success(i) : DataResult.error(() -> "Proton number must be greater than 0")).forGetter(Element::massNumber)
	).apply(instance, Element::new));
}
