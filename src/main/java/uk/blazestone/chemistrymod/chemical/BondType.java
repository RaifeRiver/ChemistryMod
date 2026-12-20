package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModRegistries;

import java.util.HashMap;

@EventBusSubscriber(modid = ChemistryMod.MODID)
public record BondType(String symbolA, String symbolB, int order, float bondEnergy) {
	public static final Codec<BondType> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.STRING.fieldOf("symbol_a").forGetter(BondType::symbolA),
			Codec.STRING.fieldOf("symbol_b").forGetter(BondType::symbolB),
			Codec.INT.fieldOf("order").forGetter(BondType::order),
			Codec.FLOAT.fieldOf("bond_energy").forGetter(BondType::bondEnergy)
	).apply(instance, BondType::new));

	private static final HashMap<String, BondType> BOND_TYPES = new HashMap<>();

	public static BondType getBondType(String a, String b, int order) {
		if (a.compareTo(b) > 0) {
			String temp = a;
			a = b;
			b = temp;
		}
		return BOND_TYPES.get(a + "_" + b + "_" + order);
	}

	@SubscribeEvent
	public static void onTagsUpdated(TagsUpdatedEvent event) {
		event.getRegistryAccess().registry(ChemistryModRegistries.BOND_TYPE_REGISTRY_KEY).ifPresent((registry) -> {
			BOND_TYPES.clear();
			for (BondType bondType : registry) {
				BOND_TYPES.put(bondType.symbolA + "_" + bondType.symbolB + "_" + bondType.order, bondType);
			}
		});
	}
}
