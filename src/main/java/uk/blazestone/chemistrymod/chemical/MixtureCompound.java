package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.*;

public record MixtureCompound(Compound compound, float moles) {
	public static final Codec<MixtureCompound> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Compound.CODEC.fieldOf("compound").forGetter(MixtureCompound::compound),
			Codec.FLOAT.fieldOf("moles").forGetter(MixtureCompound::moles)
	).apply(instance, MixtureCompound::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, MixtureCompound> STREAM_CODEC = StreamCodec.composite(
			Compound.STREAM_CODEC, MixtureCompound::compound,
			ByteBufCodecs.FLOAT, MixtureCompound::moles,
			MixtureCompound::new
	);

	public Integer[] atoms() {
		return compound.atoms();
	}

	public Bond[] bonds() {
		return compound.bonds();
	}

	public String getFormula() {
		return Compound.getSMILES(compound.atoms(), compound.bonds());
	}

	public float getHeatCapacity() {
		float mass = 0.0f;
		float heatCapacity = 0.0f;
		for (int atom : compound.atoms()) {
			Element element = Element.getElement(atom);
			mass += element.massNumber();
			heatCapacity += element.heatCapacity();
		}
		return heatCapacity / mass;
	}

	public int getValency(int index) {
		int valency = 0;
		for (Bond bond : compound.bonds()) {
			if (bond.a() == index || bond.b() == index) {
				valency += bond.count();
			}
		}
		return valency;
	}

	public int getAvailableValency(int index) {
		return Element.getElement(compound.atoms()[index]).valency() - getValency(index);
	}

	public float[] getCharges() {
		float[] charges = new float[compound.atoms().length];
		for (Bond bond : compound.bonds()) {
			float aElectronegativity = Element.getElement(compound.atoms()[bond.a()]).electronegativity();
			float bElectronegativity = Element.getElement(compound.atoms()[bond.b()]).electronegativity();
			float difference = (aElectronegativity - bElectronegativity) * bond.count();
			charges[bond.a()] += difference;
			charges[bond.b()] -= difference;
		}
		return charges;
	}

	public float getMass() {
		float mr = 0;
		for (int atom : compound.atoms()) {
			mr += Element.getElement(atom).massNumber();
		}
		return moles * mr;
	}

	@SuppressWarnings("unused")
	public float getVolume(float temperature) {
		return getMass(); // TODO: calculate volume
	}

	public MixtureCompound withMoles(float m) {
		if (m == moles) {
			return this;
		}
		return new MixtureCompound(compound, m);
	}

	public MixtureCompound withMoleChange(float change) {
		if (change == 0.0f) {
			return this;
		}
		return withMoles(moles + change);
	}

	public boolean equalsIgnoreMoles(MixtureCompound other) {
		if (other == null) {
			return false;
		}
		if (compound.atoms().length != other.compound.atoms().length || compound.bonds().length != other.compound.bonds().length) {
			return false;
		}
		List<Integer> sortedAtoms = Arrays.stream(compound.atoms()).sorted().toList();
		List<Integer> otherSortedAtoms = Arrays.stream(other.compound.atoms()).sorted().toList();
		if (!sortedAtoms.equals(otherSortedAtoms)) {
			return false;
		}
		Bond[] sortedBonds = Arrays.copyOf(compound.bonds(), compound.bonds().length);
		Arrays.sort(sortedBonds, Comparator.comparingInt(Objects::hashCode));
		Bond[] otherSortedBonds = Arrays.copyOf(other.compound.bonds(), other.compound.bonds().length);
		Arrays.sort(otherSortedBonds, Comparator.comparingInt(Objects::hashCode));
		return Arrays.equals(sortedBonds, otherSortedBonds);
	}

	public ArrayList<ReactiveSite> getReactiveSites() {
		ArrayList<ReactiveSite> reactiveSites = new ArrayList<>();
		float[] charges = getCharges();
		for (int i = 0; i < compound.atoms().length; i++) {
			int valency = getAvailableValency(i);
			if (valency > 0) {
				reactiveSites.add(new ReactiveSite(i, -1, -1, Math.min(valency, 3), Float.POSITIVE_INFINITY));
			}
		}
		for (int i = 0; i < compound.bonds().length; i++) {
			Bond bond = compound.bonds()[i];
			float chargeDifference = Math.abs(charges[bond.a()] - charges[bond.b()]);
			reactiveSites.add(new ReactiveSite(bond.a(), bond.b(), i, bond.count(), chargeDifference));
			reactiveSites.add(new ReactiveSite(bond.b(), bond.a(), i, bond.count(), chargeDifference));
		}
		return reactiveSites;
	}

	public int getConjugatedBonds() {
		boolean[] piAtoms = new boolean[compound.atoms().length];
		for (Bond bond : compound.bonds()) {
			if (bond.count() > 1) {
				piAtoms[bond.a()] = true;
				piAtoms[bond.b()] = true;
			}
		}
		boolean[] visited = new boolean[compound.atoms().length];
		float maxN = 0.0f;
		for (int i = 0; i < compound.atoms().length; i++){
			if (visited[i] || !piAtoms[i]) {
				continue;
			}
			visited[i] = true;
			ArrayDeque<Integer> queue = new ArrayDeque<>();
			queue.add(i);
			Set<Bond> connectedBonds = new HashSet<>();
			while (!queue.isEmpty()) {
				int index = queue.removeFirst();
				for (Bond bond : compound.bonds()) {
					if (bond.a() == index || bond.b() == index) {
						int index2 = bond.a() == index ? bond.b() : bond.a();
						if (piAtoms[index2]) {
							if (bond.count() > 1) {
								connectedBonds.add(bond);
							}
							if (!visited[index2]) {
								queue.add(index2);
								visited[index2] = true;
							}
						}
					}
				}
			}
			float n = 0.0f;
			for (Bond bond : connectedBonds) {
				if (bond.count() > 1) {
					n++;
				}
			}
			if (n > maxN) {
				maxN = n;
			}
		}
		return Math.round(maxN);
	}

	public float getAbsorbedWavelength() {
		float minDeltaE = 8.0f;
		for (Bond bond : compound.bonds()) {
			Element a = Element.getElement(compound.atoms()[bond.a()]);
			Element b = Element.getElement(compound.atoms()[bond.b()]);
			float averagePeriod = (a.getPeriod() + b.getPeriod()) * 0.5f;
			int aGroup = a.getGroup();
			int bGroup = b.getGroup();
			boolean aLonePairs = aGroup >= 15 && aGroup <= 17;
			boolean bLonePairs = bGroup >= 15 && bGroup <= 17;
			float deltaE;
			if (bond.count() == 1 && aGroup == 17 && bGroup == 17) {
				deltaE = 4.2f - 0.38f * averagePeriod;
			}
			else if (bond.count() == 1 && aLonePairs && bLonePairs) {
				deltaE = 6.2f - 0.82f * averagePeriod;
			}
			else if (bond.count() > 1 && (aLonePairs || bLonePairs)) {
				deltaE = 5.4f - 0.45f * averagePeriod;
			}
			else if (bond.count() > 1) {
				deltaE = 7.2f - 0.35f * averagePeriod;
			}
			else {
				deltaE = 8.5f - 0.3f * averagePeriod;
			}
			if (deltaE < minDeltaE) {
				minDeltaE = deltaE;
			}
		}
		int conjugatedBonds = getConjugatedBonds();
		if (conjugatedBonds >= 2) {
			float conjugatedDeltaE = 2.14f + 4.95f * (float) Math.exp(-0.14f * (conjugatedBonds - 1));
			if (conjugatedDeltaE < minDeltaE) {
				minDeltaE = conjugatedDeltaE;
			}
		}
		return 1240.0f / Math.max(1.5f, minDeltaE);
	}

	public float getIntensity() {
		int conjugatedBonds = getConjugatedBonds();
		float absorptivity;
		if (conjugatedBonds > 1) {
			absorptivity = 0.5f * conjugatedBonds;
		}
		else {
			boolean piBond = false;
			float maxHalogenAbsorptivity = 0.0f;
			for (Bond bond : compound.bonds()) {
				Element a = Element.getElement(compound.atoms()[bond.a()]);
				Element b = Element.getElement(compound.atoms()[bond.b()]);
				if (bond.count() == 1 && a.getGroup() == 17 && b.getGroup() == 17) {
					float averagePeriod = (a.getPeriod() + b.getPeriod()) * 0.5f;
					float halogenAbsorptivity = 0.2f * (float) Math.pow(averagePeriod - 1.0f, 2.0f);
					if (halogenAbsorptivity > maxHalogenAbsorptivity) {
						maxHalogenAbsorptivity = halogenAbsorptivity;
					}
				}
				else if (bond.count() > 1) {
					piBond = true;
					break;
				}
			}
			if (maxHalogenAbsorptivity > 0.0f) {
				absorptivity = maxHalogenAbsorptivity;
			}
			else {
				absorptivity = piBond ? 0.3f : 0.05f;
			}
		}
		return absorptivity;
	}
}
