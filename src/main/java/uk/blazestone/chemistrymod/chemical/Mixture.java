package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import uk.blazestone.chemistrymod.ChemistryMod;

import java.util.*;

public record Mixture(List<MixtureCompound> mixtureCompounds, float thermalEnergy) {
	public static final Codec<Mixture> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			MixtureCompound.CODEC.listOf().fieldOf("compounds").forGetter(Mixture::mixtureCompounds),
			Codec.FLOAT.fieldOf("thermal_energy").forGetter(Mixture::thermalEnergy)
	).apply(instance, Mixture::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, Mixture> STREAM_CODEC = StreamCodec.composite(
			MixtureCompound.STREAM_CODEC.apply(ByteBufCodecs.list()), Mixture::mixtureCompounds,
			ByteBufCodecs.FLOAT, Mixture::thermalEnergy,
			Mixture::new
	);

	public float getMass() {
		float mass = 0.0f;
		for (MixtureCompound mixtureCompound : mixtureCompounds) {
			mass += mixtureCompound.getMass();
		}
		return mass;
	}

	public float getVolume() {
		float volume = 0.0f;
		for (MixtureCompound mixtureCompound : mixtureCompounds) {
			volume += mixtureCompound.getVolume(thermalEnergy);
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
		for (MixtureCompound mixtureCompound : mixtureCompounds) {
			heatCapacity += mixtureCompound.getMass() / mass * mixtureCompound.getHeatCapacity();
		}
		return heatCapacity;
	}

	private static float gaussian(float x, float mu, float sigma1, float sigma2) {
		float t = (x - mu) / (x < mu ? sigma1 : sigma2);
		return (float) Math.exp(-0.5f * t * t);
	}

	private float getGammaCorrected(float linear) {
		return linear <= 0.0031308f ? linear * 12.92f : 1.055f * (float) Math.pow(linear, 0.41666666f) - 0.055f;
	}

	public int getRGBColour() {
		float[] absorbedWavelengths = new float[mixtureCompounds.size()];
		float[] intensities = new float[mixtureCompounds.size()];
		for (int i = 0; i < mixtureCompounds.size(); i++) {
			MixtureCompound mixtureCompound = mixtureCompounds.get(i);
			absorbedWavelengths[i] = mixtureCompound.getAbsorbedWavelength();
			intensities[i] = mixtureCompound.getIntensity();
		}
		float x = 0.0f;
		float y = 0.0f;
		float z = 0.0f;
		float whiteX = 0.0f;
		float whiteY = 0.0f;
		float whiteZ = 0.0f;
		for (int lambda = 380; lambda <= 750; lambda += 5) {
			float absorbance = 0.0f;
			for (int i = 0; i < mixtureCompounds.size(); i++) {
				float difference = lambda - absorbedWavelengths[i];
				absorbance += intensities[i] * (float) Math.exp(difference * difference / -5000.0f);
			}
			float transmittance = (float) Math.pow(10.0f, -absorbance);
			float x2 = 1.056f * gaussian(lambda, 599.8f, 37.9f, 31.0f) + 0.362f * gaussian(lambda, 442.0f, 16.0f, 26.7f) - 0.065f * gaussian(lambda, 501.1f, 20.4f, 26.2f);
			x += transmittance * x2;
			whiteX += x2;
			float y2 = 0.821f * gaussian(lambda, 568.8f, 46.9f, 40.5f) + 0.286f * gaussian(lambda, 530.9f, 16.3f, 31.1f);
			y += transmittance * y2;
			whiteY += y2;
			float z2 = 1.217f * gaussian(lambda, 437.0f, 11.8f, 36.0f) + 0.681f * gaussian(lambda, 459.0f, 26.0f, 13.8f);
			z += transmittance * z2;
			whiteZ += z2;
		}
		x = (x / whiteX) * 0.95047f;
		y /= whiteY;
		z = (z / whiteZ) * 1.08883f;
		float r = Math.clamp(3.2406f * x - 1.5372f * y - 0.4986f * z, 0.0f, 1.0f);
		float g = Math.clamp(-0.9689f * x + 1.8758f * y + 0.0415f * z, 0.0f, 1.0f);
		float b = Math.clamp(0.0557f * x - 0.204f * y + 1.057f * z, 0.0f, 1.0f);
		float a = Math.clamp(1.0f - Math.min(r, Math.min(g, b)), 0.0f, 1.0f);
		int ri = Math.round(getGammaCorrected(r) * 255.0f);
		int gi = Math.round(getGammaCorrected(g) * 255.0f);
		int bi = Math.round(getGammaCorrected(b) * 255.0f);
		int ai = Math.round(a * 255.0f);
		return ai << 24 | ri << 16 | gi << 8 | bi;
	}

	public float getTemperature() {
		if (getMass() == 0) {
			return 0.0f;
		}
		return thermalEnergy / (getHeatCapacity() * getMass());
	}

	public Mixture withThermalEnergy(float thermalEnergy) {
		return new Mixture(mixtureCompounds, thermalEnergy);
	}

	public Mixture withThermalEnergyChange(float change) {
		return withThermalEnergy(thermalEnergy + change);
	}

	public Mixture withTemperature(float temperature) {
		return withThermalEnergy(temperature * getHeatCapacity() * getMass());
	}

	public Mixture withTransfer(Mixture other, float transfer) {
		if (transfer == 0.0f) {
			return this;
		}
		List<MixtureCompound> newMixtureCompounds;
		float newThermalEnergy;
		if (transfer < 0.0f) {
			newMixtureCompounds = new ArrayList<>();
			float volume = getVolume();
			float fractionRemoved = transfer / volume;
			for (MixtureCompound mixtureCompound : mixtureCompounds) {
				newMixtureCompounds.add(mixtureCompound.withMoleChange(mixtureCompound.moles() * fractionRemoved));
			}
			newThermalEnergy = thermalEnergy * (1.0f + fractionRemoved);
		}
		else {
			newMixtureCompounds = new ArrayList<>(mixtureCompounds);
			float volume = other.getVolume();
			newThermalEnergy = thermalEnergy + other.thermalEnergy * transfer / other.getMass();
			for (MixtureCompound mixtureCompound : other.mixtureCompounds) {
				boolean found = false;
				ListIterator<MixtureCompound> iterator = newMixtureCompounds.listIterator();
				while (iterator.hasNext()) {
					MixtureCompound next = iterator.next();
					if (next.equalsIgnoreMoles(mixtureCompound)) {
						iterator.set(next.withMoleChange(mixtureCompound.moles() / volume * transfer));
						found = true;
						break;
					}
				}
				if (!found) {
					newMixtureCompounds.add(mixtureCompound.withMoles(mixtureCompound.moles() / volume * transfer));
				}
			}
		}
		return new Mixture(newMixtureCompounds, newThermalEnergy);
	}

	public float getTotalMoles() {
		float moles = 0.0f;
		for (MixtureCompound mixtureCompound : mixtureCompounds) {
			moles += mixtureCompound.moles();
		}
		return moles;
	}

	private float attemptReaction(List<MixtureCompound> mixtureCompounds, int aIndex, int bIndex, float thermalEnergy, float maxReactedMoles) {
		MixtureCompound a = mixtureCompounds.get(aIndex);
		MixtureCompound b = mixtureCompounds.get(bIndex);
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
				Element aElement = Element.getElement(a.atoms()[aSite.atom()]);
				Element bElement = Element.getElement(b.atoms()[bSite.atom()]);
				float electronegativityDifference = Math.abs(aElement.electronegativity() - bElement.electronegativity());
				if (electronegativityDifference < 0.3f && !noBrokenBonds) {
					continue;
				}
				float aBrokenEnergy = 0.0f;
				if (aSite.brokenBond() != -1) {
					BondType bondType = BondType.getBondType(aElement.symbol(), Element.getElement(a.atoms()[aSite.atom2()]).symbol(), bondCount);
					if (bondType == null) {
						ChemistryMod.LOGGER.warn("Missing bond type data between {} and {}", aElement.name(), Element.getElement(a.atoms()[aSite.atom2()]).name());
						continue;
					}
					aBrokenEnergy = bondType.bondEnergy();
				}
				float bBrokenEnergy = 0.0f;
				if (bSite.brokenBond() != -1) {
					BondType bondType = BondType.getBondType(bElement.symbol(), Element.getElement(b.atoms()[bSite.atom2()]).symbol(), bondCount);
					if (bondType == null) {
						ChemistryMod.LOGGER.warn("Missing bond type data between {} and {}", bElement.name(), Element.getElement(b.atoms()[bSite.atom2()]).name());
						continue;
					}
					bBrokenEnergy = bondType.bondEnergy();
				}
				BondType formedBondType = BondType.getBondType(aElement.symbol(), bElement.symbol(), bondCount);
				if (formedBondType == null) {
					ChemistryMod.LOGGER.warn("Missing bond type data between {} and {}", aElement.name(), bElement.name());
					continue;
				}
				float formedEnergy = formedBondType.bondEnergy();
				if (aSite.atom2() != -1 && bSite.atom2() != -1) {
					BondType bondType = BondType.getBondType(Element.getElement(a.atoms()[aSite.atom2()]).symbol(), Element.getElement(b.atoms()[bSite.atom2()]).symbol(), bondCount);
					if (bondType == null) {
						ChemistryMod.LOGGER.warn("Missing bond type data between {} and {}", Element.getElement(a.atoms()[aSite.atom2()]).name(), Element.getElement(b.atoms()[bSite.atom2()]).name());
						continue;
					}
					formedEnergy += bondType.bondEnergy();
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
			return 0.0f;
		}
		ArrayList<Integer> atoms = new ArrayList<>(Arrays.asList(a.atoms()));
		int bOffset = atoms.size();
		atoms.addAll(Arrays.asList(b.atoms()));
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
		if (bestAReactiveSite.atom2() != -1 && bestBReactiveSite.atom2() != -1) {
			bonds.add(new Bond(bestAReactiveSite.atom2(), bestBReactiveSite.atom2() + bOffset, bestBondCount));
		}
		boolean[] visited = new boolean[atoms.size()];
		ArrayList<MixtureCompound> products = new ArrayList<>();
		float reactedMoles = Math.min(maxReactedMoles, aIndex == bIndex ? a.moles() / 2.0f : Math.min(a.moles(), b.moles()));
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
				ArrayList<Integer> newAtoms = new ArrayList<>();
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
				Compound compound = Compound.loadCompound(Compound.getSMILES(newAtoms.toArray(Integer[]::new), newBonds.toArray(Bond[]::new)));
				if (compound == null) {
					return 0.0f;
				}
				MixtureCompound mixtureCompound = new MixtureCompound(compound, reactedMoles);
				ListIterator<MixtureCompound> productIterator = products.listIterator();
				while(productIterator.hasNext()) {
					MixtureCompound product = productIterator.next();
					if (product.equalsIgnoreMoles(mixtureCompound)) {
						productIterator.set(product.withMoleChange(reactedMoles));
						found = true;
						break;
					}
				}
				if (!found) {
					products.add(mixtureCompound);
				}
			}
		}
		if (aIndex == bIndex) {
			if (Math.abs(a.moles() - reactedMoles * 2.0f) < 0.00000001f) {
				mixtureCompounds.remove(a);
			}
			else {
				mixtureCompounds.set(mixtureCompounds.indexOf(a), a.withMoleChange(reactedMoles * -2.0f));
			}
		}
		else {
			if (Math.abs(a.moles() - reactedMoles) < 0.00000001f) {
				mixtureCompounds.remove(a);
			}
			else {
				mixtureCompounds.set(mixtureCompounds.indexOf(a), a.withMoleChange(-reactedMoles));
			}
			if (Math.abs(b.moles() - reactedMoles) < 0.00000001f) {
				mixtureCompounds.remove(b);
			}
			else {
				mixtureCompounds.set(mixtureCompounds.indexOf(b), b.withMoleChange(-reactedMoles));
			}
		}
		for (MixtureCompound product : products) {
			boolean found = false;
			ListIterator<MixtureCompound> compoundIterator = mixtureCompounds.listIterator();
			while(compoundIterator.hasNext()) {
				MixtureCompound mixtureCompound = compoundIterator.next();
				if (product.equalsIgnoreMoles(mixtureCompound)) {
					compoundIterator.set(mixtureCompound.withMoleChange(product.moles()));
					found = true;
					break;
				}
			}
			if (!found) {
				mixtureCompounds.add(product);
			}
		}
		return -energyChange * reactedMoles;
	}

	public Mixture withUpdate(float deltaTime) {
		List<MixtureCompound> newMixtureCompounds = new ArrayList<>(mixtureCompounds);
		float newThermalEnergy = thermalEnergy;
		for (int aIndex = 0; aIndex < newMixtureCompounds.size(); aIndex++) {
			for (int bIndex = 0; bIndex < newMixtureCompounds.size(); bIndex++) {
				float moles = 0.0f;
				for (MixtureCompound mixtureCompound : newMixtureCompounds) {
					moles += mixtureCompound.moles();
				}
				newThermalEnergy += attemptReaction(newMixtureCompounds, aIndex, bIndex, newThermalEnergy, moles * deltaTime);
				if (aIndex >= newMixtureCompounds.size()) {
					break;
				}
			}
		}
		return new Mixture(newMixtureCompounds, newThermalEnergy);
	}
}
