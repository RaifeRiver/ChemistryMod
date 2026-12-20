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
								if (!visited[index2]) {
									queue.add(index2);
									visited[index2] = true;
								}
							}
						}
					}
				}
			}
			float n = 0.0f;
			for (Bond bond : connectedBonds) {
				n += bond.count();
			}
			if (n > maxN) {
				maxN = n;
			}
		}
		return Math.round(maxN);
	}

	public float getAbsorbedWavelength() {
		int conjugatedBonds = getConjugatedBonds();
		if (conjugatedBonds == 0) {
			return 160.0f;
		}
		return 580.0f - 405.0f * (float) Math.exp(-0.11f * (conjugatedBonds - 1));
	}

	public float getIntensity() {
		return 0.8f * getConjugatedBonds();
	}

	public static float getBondEnergy(Element a, Element b, int count) {
		float electronegativityDifference = a.electronegativity() - b.electronegativity();
		float countScale = 1.0f;
		if (count == 2) {
			countScale = 1.75f;
		}
		else if (count == 3) {
			countScale = 2.4f;
		}
		return ((a.bondEnergy() + b.bondEnergy()) / 2.0f + 96.48f * electronegativityDifference * electronegativityDifference) * countScale;
	}
}
