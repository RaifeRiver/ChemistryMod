package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.*;

public record Mixture(List<Compound> compounds, float temperature) {
	public static final Codec<Mixture> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Compound.CODEC.listOf().fieldOf("compounds").forGetter(Mixture::compounds),
			Codec.FLOAT.fieldOf("temperature").forGetter(Mixture::temperature)
	).apply(instance, Mixture::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, Mixture> STREAM_CODEC = StreamCodec.composite(
			Compound.STREAM_CODEC.apply(ByteBufCodecs.list()), Mixture::compounds,
			ByteBufCodecs.FLOAT, Mixture::temperature,
			Mixture::new
	);

	public float getMass() {
		float mass = 0.0f;
		for (Compound compound : compounds) {
			mass += compound.getMass();
		}
		return mass;
	}

	public float getVolume() {
		float volume = 0.0f;
		for (Compound compound : compounds) {
			volume += compound.getVolume(temperature);
		}
		return volume;
	}

	public float getMaxTransfer(float capacity, float transfer) {
		float volume = getTotalMoles();
		if (transfer > 0.0f) {
			return Math.min(transfer, capacity - volume);
		}
		else {
			return -Math.min(-transfer, volume);
		}
	}

	public float getHeatCapacity() {
		float mass = getMass();
		float heatCapacity = 0.0f;
		for (Compound compound : compounds) {
			heatCapacity += compound.getMass() / mass * compound.getHeatCapacity();
		}
		return heatCapacity;
	}

	public Mixture withTransfer(Mixture other, float transfer) {
		if (transfer == 0.0f) {
			return this;
		}
		List<Compound> newCompounds;
		float newTemperature = temperature;
		if (transfer < 0.0f) {
			newCompounds = new ArrayList<>();
			float volume = getVolume();
			for (Compound compound : compounds) {
				float compoundVolume = compound.getVolume(temperature);
				float volumeFraction = compoundVolume / volume;
				newCompounds.add(compound.withMoleChange(compound.moles() * volumeFraction * -transfer));
			}
		}
		else {
			newCompounds = new ArrayList<>(compounds);
			float volume = other.getVolume();
			float heatCapacity = getMass() * getHeatCapacity();
			float transferHeatCapacity = transfer * other.getHeatCapacity();
			newTemperature = (heatCapacity * temperature + transferHeatCapacity * other.temperature) / (heatCapacity + transferHeatCapacity);
			for (Compound compound : other.compounds) {
				boolean found = false;
				ListIterator<Compound> iterator = newCompounds.listIterator();
				while (iterator.hasNext()) {
					Compound next = iterator.next();
					if (next.equalsIgnoreMoles(compound)) {
						iterator.set(next.withMoleChange(compound.moles() / volume * transfer));
						found = true;
						break;
					}
				}
				if (!found) {
					newCompounds.add(compound.withMoles(compound.moles() / volume * transfer));
				}
			}
		}
		return new Mixture(newCompounds, newTemperature);
	}

	public float getTotalMoles() {
		float moles = 0.0f;
		for (Compound compound : compounds) {
			moles += compound.moles();
		}
		return moles;
	}

	private void attemptReaction(List<Compound> compounds, int aIndex, int bIndex, float thermalEnergy, float maxReactedMoles) {
		Compound a = compounds.get(aIndex);
		Compound b = compounds.get(bIndex);
		ArrayList<ReactiveSite> aReactiveSites = a.getReactiveSites();
		ArrayList<ReactiveSite> bReactiveSites = b.getReactiveSites();
		float energyChange = thermalEnergy;
		ReactiveSite bestAReactiveSite = null;
		ReactiveSite bestBReactiveSite = null;
		int bestBondCount = 0;
		for (ReactiveSite aSite : aReactiveSites) {
			for (ReactiveSite bSite : bReactiveSites) {
				int bondCount;
				boolean noBrokenBonds = aSite.brokenBond() == -1 && bSite.brokenBond() == -1;
				if (noBrokenBonds) {
					bondCount = Math.min(aSite.bondCount(), bSite.bondCount());
				}
				else if (aSite.bondCount() == bSite.bondCount()) {
					bondCount = aSite.bondCount();
				}
				else {
					continue;
				}
				Element aElement = a.atoms().get(aSite.atom()).value();
				Element bElement = b.atoms().get(bSite.atom()).value();
				float electronegativityDifference = Math.abs(aElement.electronegativity() - bElement.electronegativity());
				if (electronegativityDifference < 0.3f && !noBrokenBonds) {
					continue;
				}
				float aBrokenEnergy = 0.0f;
				if (aSite.brokenBond() != -1) {
					aBrokenEnergy = Compound.getBondEnergy(aElement, a.atoms().get(aSite.atom2()).value(), bondCount);
				}
				float bBrokenEnergy = 0.0f;
				if (bSite.brokenBond() != -1) {
					bBrokenEnergy = Compound.getBondEnergy(bElement, b.atoms().get(bSite.atom2()).value(), bondCount);
				}
				float formedEnergy = Compound.getBondEnergy(aElement, bElement, bondCount);
				if (aSite.atom2() != -1 && bSite.atom2() != -1) {
					formedEnergy += Compound.getBondEnergy(a.atoms().get(aSite.atom2()).value(), b.atoms().get(bSite.atom2()).value(), bondCount);
				}
				float bondEnergy = aBrokenEnergy + bBrokenEnergy - formedEnergy;
				float activationEnergy = Math.max(40.0f + 0.5f * bondEnergy, 0.0f);
				if (bondEnergy < energyChange && activationEnergy < thermalEnergy) {
					energyChange = bondEnergy;
					bestAReactiveSite = aSite;
					bestBReactiveSite = bSite;
					bestBondCount = bondCount;
				}
			}
		}
		if (bestAReactiveSite == null || bestBReactiveSite == null) {
			return;
		}
		ArrayList<Holder<Element>> atoms = new ArrayList<>();
		for (Holder<Element> atom : a.atoms()) {
			atoms.add(atom);
		}
		int bOffset = atoms.size();
		for (Holder<Element> atom : b.atoms()) {
			atoms.add(atom);
		}
		ArrayList<Bond> bonds = new ArrayList<>();
		for (int i = 0; i < a.bonds().length; i++) {
			if (i != bestAReactiveSite.brokenBond()) {
				bonds.add(a.bonds()[i]);
			}
		}
		for (int i = 0; i < b.bonds().length; i++) {
			if (i != bestBReactiveSite.brokenBond()) {
				Bond bond = b.bonds()[i];
				bonds.add(new Bond(bond.a() + bOffset, bond.b() + bOffset, bond.count()));
			}
		}
		bonds.add(new Bond(bestAReactiveSite.atom(), bestBReactiveSite.atom() + bOffset, bestBondCount));
		boolean[] visited = new boolean[atoms.size()];
		ArrayList<Compound> products = new ArrayList<>();
		float reactedMoles = Math.min(maxReactedMoles, Math.min(a.moles(), b.moles()));
		for (int i = 0; i < atoms.size(); i++) {
			if (!visited[i]) {
				visited[i] = true;
				ArrayList<Integer> indices = new ArrayList<>();
				ArrayDeque<Integer> queue = new ArrayDeque<>();
				queue.add(i);
				while (!queue.isEmpty()) {
					int index = queue.removeFirst();
					indices.add(index);
					for(Bond bond : bonds) {
						if (bond.a() == index) {
							if (!visited[bond.b()]) {
								visited[bond.b()] = true;
								queue.add(bond.b());
							}
						}
						else if (bond.b() == index && !visited[bond.a()]) {
							visited[bond.a()] = true;
							queue.add(bond.a());
						}
					}
				}
				ArrayList<Holder<Element>> newAtoms = new ArrayList<>();
				int[] indexMap = new int[atoms.size()];
				Arrays.fill(indexMap, -1);
				for(int j = 0; j < indices.size(); j++) {
					int index = indices.get(j);
					indexMap[index] = j;
					newAtoms.add(atoms.get(index));
				}
				ArrayList<Bond> newBonds = new ArrayList<>();
				for(Bond bond : bonds) {
					int aIndex2 = indexMap[bond.a()];
					int bIndex2 = indexMap[bond.b()];
					if (aIndex2 != -1 && bIndex2 != -1) {
						newBonds.add(new Bond(aIndex2, bIndex2, bond.count()));
					}
				}
				boolean found = false;
				Compound compound = new Compound(HolderSet.direct(newAtoms), newBonds.toArray(Bond[]::new), reactedMoles);
				ListIterator<Compound> productIterator = products.listIterator();
				while(productIterator.hasNext()) {
					Compound product = productIterator.next();
					if (product.equalsIgnoreMoles(compound)) {
						productIterator.set(product.withMoleChange(reactedMoles));
						found = true;
						break;
					}
				}
				if (!found) {
					products.add(compound);
				}
			}
		}
		if (a.moles() == reactedMoles) {
			compounds.remove(a);
		}
		else {
			compounds.set(compounds.indexOf(a), a.withMoleChange(-reactedMoles));
		}
		if (b.moles() == reactedMoles) {
			compounds.remove(b);
		}
		else {
			compounds.set(compounds.indexOf(b), b.withMoleChange(-reactedMoles));
		}
		for(Compound product : products) {
			boolean found = false;
			ListIterator<Compound> compoundIterator = compounds.listIterator();
			while(compoundIterator.hasNext()) {
				Compound compound = compoundIterator.next();
				if (product.equalsIgnoreMoles(compound)) {
					compoundIterator.set(compound.withMoleChange(product.moles()));
					found = true;
					break;
				}
			}
			if (!found) {
				compounds.add(product);
			}
		}
	}

	public Mixture withUpdate(float deltaTime) {
		if (compounds.size() < 2) {
			return this;
		}
		List<Compound> newCompounds = new ArrayList<>(compounds);
		for (int aIndex = 0; aIndex < newCompounds.size(); aIndex++) {
			for (int bIndex = 0; bIndex < newCompounds.size(); bIndex++) {
				if (aIndex == bIndex) {
					continue;
				}
				float thermalEnergy = 0.0f;
				for (Compound compound : newCompounds) {
					thermalEnergy += compound.getHeatCapacity() * compound.moles() * temperature / 1000.0f;
				}
				float moles = 0.0f;
				for (Compound compound : newCompounds) {
					moles += compound.moles();
				}
				attemptReaction(newCompounds, aIndex, bIndex, thermalEnergy, moles * deltaTime);
				if (aIndex >= newCompounds.size()) {
					break;
				}
			}
		}
		return new Mixture(newCompounds, temperature);
	}
}
