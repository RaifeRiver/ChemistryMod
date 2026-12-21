package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModRegistries;

import java.util.HashMap;
import java.util.function.Consumer;

@EventBusSubscriber(modid = ChemistryMod.MODID)
public record Element(String name, String symbol, int protonNumber, float massNumber, float heatCapacity, float electronegativity, int valency) {
	public static final Codec<Element> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.STRING.fieldOf("name").forGetter(Element::name),
			Codec.STRING.fieldOf("symbol").forGetter(Element::symbol),
			Codec.INT.fieldOf("proton_number").validate((i) ->  i > 0 ? DataResult.success(i) : DataResult.error(() -> "Proton number must be greater than 0")).forGetter(Element::protonNumber),
			Codec.FLOAT.fieldOf("mass_number").validate((f) ->  f > 0 ? DataResult.success(f) : DataResult.error(() -> "Proton number must be greater than 0")).forGetter(Element::massNumber),
			Codec.FLOAT.fieldOf("heat_capacity").validate((f) -> f >= 0 ? DataResult.success(f) : DataResult.error(() -> "Heat capacity must be at least 0")).forGetter(Element::heatCapacity),
			Codec.FLOAT.fieldOf("electronegativity").forGetter(Element::electronegativity),
			Codec.INT.fieldOf("valency").validate((i) -> i >= 0 ? DataResult.success(i) : DataResult.error(() -> "Valency must be at least 0")).forGetter(Element::valency)
	).apply(instance, Element::new));

	public int getPeriod() {
		if (protonNumber <= 2) {
			return 1;
		}
		if (protonNumber <= 10) {
			return 2;
		}
		if (protonNumber <= 18) {
			return 3;
		}
		if (protonNumber <= 36) {
			return 4;
		}
		if (protonNumber <= 54) {
			return 5;
		}
		return 6;
	}

	public int getGroup() {
		if (protonNumber == 1) {
			return 1;
		}
		if (protonNumber == 2) {
			return 18;
		}
		if (protonNumber <= 4) {
			return protonNumber - 2;
		}
		if (protonNumber <= 10) {
			return protonNumber + 8;
		}
		if (protonNumber <= 12) {
			return protonNumber - 10;
		}
		if (protonNumber <= 18) {
			return protonNumber;
		}
		if (protonNumber <= 36) {
			return protonNumber - 18;
		}
		if (protonNumber <= 54) {
			return protonNumber - 36;
		}
		return protonNumber - 54;
	}

	private static final HashMap<Integer, Element> ELEMENTS = new HashMap<>();

	public static Element getElement(int protonNumber) {
		return ELEMENTS.get(protonNumber);
	}

	public static void forEachElement(Consumer<Element> consumer) {
		ELEMENTS.forEach((key, value) -> consumer.accept(value));
	}

	@SubscribeEvent
	public static void onTagsUpdated(TagsUpdatedEvent event) {
		event.getRegistryAccess().registry(ChemistryModRegistries.ELEMENT_REGISTRY_KEY).ifPresent((registry) -> {
			ELEMENTS.clear();
			for (Element element : registry) {
				ELEMENTS.put(element.protonNumber, element);
			}
		});
	}
}
