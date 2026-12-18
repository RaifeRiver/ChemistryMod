package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;

public record Mixture(List<Compound> compounds) {
	public static final Codec<Mixture> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Compound.CODEC.listOf().fieldOf("compounds").forGetter(Mixture::compounds)
	).apply(instance, Mixture::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, Mixture> STREAM_CODEC = StreamCodec.composite(
			Compound.STREAM_CODEC.apply(ByteBufCodecs.list()), Mixture::compounds,
			Mixture::new
	);

	public float getVolume() {
		return compounds.stream().reduce(0.0f, (a, b) -> a + b.volume(), Float::sum);
	}

	public float getMaxTransfer(float capacity, float transfer) {
		float volume = getVolume();
		if (transfer > 0.0f) {
			return Math.min(transfer, capacity - volume);
		}
		else {
			return -Math.min(-transfer, volume);
		}
	}

	public Mixture withTransfer(Mixture other, float transfer) {
		if (transfer == 0.0f) {
			return this;
		}
		List<Compound> newCompounds;
		if (transfer < 0.0f) {
			newCompounds = new ArrayList<>();
			float volume = getVolume();
			for (Compound compound : compounds) {
				float newVolume = compound.volume() + compound.volume() / volume * transfer;
				if (newVolume > 0.0f) {
					newCompounds.add(new Compound(compound.elements(), compound.bonds(), newVolume));
				}
			}
		}
		else {
			newCompounds = new ArrayList<>(compounds);
			float volume = other.getVolume();
			for (Compound compound : other.compounds) {
				boolean found = false;
				ListIterator<Compound> iterator = newCompounds.listIterator();
				while (iterator.hasNext()) {
					Compound next = iterator.next();
					if (next.equalsIgnoreVolume(compound)) {
						iterator.set(next.withVolumeChange(compound.volume() / volume * transfer));
						found = true;
						break;
					}
				}
				if (!found) {
					newCompounds.add(compound.withVolume(compound.volume() / volume * transfer));
				}
			}
		}
		return new Mixture(newCompounds);
	}
}
