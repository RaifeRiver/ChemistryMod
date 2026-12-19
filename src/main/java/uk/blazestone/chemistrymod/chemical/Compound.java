package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import uk.blazestone.chemistrymod.registry.ChemistryModRegistries;

import java.util.*;
import java.util.stream.Collectors;

public record Compound(HolderSet<Element> atoms, Bond[] bonds, float moles) {
	public static final Codec<Compound> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			RegistryCodecs.homogeneousList(ChemistryModRegistries.ELEMENT_REGISTRY_KEY).fieldOf("atoms").forGetter(Compound::atoms),
			Bond.CODEC.listOf().xmap((list) -> list.toArray(Bond[]::new), Arrays::asList).fieldOf("bonds").forGetter(Compound::bonds),
			Codec.FLOAT.fieldOf("moles").forGetter(Compound::moles)
	).apply(instance, Compound::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, Compound> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.holderSet(ChemistryModRegistries.ELEMENT_REGISTRY_KEY), Compound::atoms,
			Bond.STREAM_CODEC.apply(ByteBufCodecs.list()).map((list) -> list.toArray(Bond[]::new), Arrays::asList), Compound::bonds,
			ByteBufCodecs.FLOAT, Compound::moles,
			Compound::new
	);

	public String getFormula() {
		StringBuilder formula = new StringBuilder();
		atoms.stream().collect(Collectors.groupingBy((atom) -> atom.value().symbol(), Collectors.counting())).entrySet().stream().sorted(Map.Entry.comparingByKey()).forEachOrdered((atom) -> {
			formula.append(atom.getKey());
			if (atom.getValue() > 1) {
				formula.append(atom.getValue());
			}
		});
		return formula.toString();
	}

	public float getHeatCapacity() {
		float mass = 0.0f;
		float heatCapacity = 0.0f;
		for (Holder<Element> atomHolder : atoms) {
			Element atom = atomHolder.value();
			mass += atom.massNumber();
			heatCapacity += atom.heatCapacity();
		}
		return heatCapacity / mass;
	}

	public int getValency(int index) {
		int valency = 0;
		for (Bond bond : bonds) {
			if (bond.a() == index || bond.b() == index) {
				valency += bond.count();
			}
		}
		return valency;
	}

	public int getAvailableValency(int index) {
		return atoms.get(index).value().valency() - getValency(index);
	}

	public float[] getCharges() {
		float[] charges = new float[atoms.size()];
		for (Bond bond : bonds) {
			float aElectronegativity = atoms.get(bond.a()).value().electronegativity();
			float bElectronegativity = atoms.get(bond.b()).value().electronegativity();
			float difference = (aElectronegativity - bElectronegativity) * bond.count();
			charges[bond.a()] += difference;
			charges[bond.b()] -= difference;
		}
		return charges;
	}

	public float getMass() {
		float mr = 0;
		for (Holder<Element> atom : atoms) {
			mr += atom.value().massNumber();
		}
		return moles * mr;
	}

	@SuppressWarnings("unused")
	public float getVolume(float temperature) {
		return getMass(); // TODO: calculate volume
	}

	public Compound withMoles(float m) {
		if (m == moles) {
			return this;
		}
		return new Compound(atoms, bonds, m);
	}

	public Compound withMoleChange(float change) {
		if (change == 0.0f) {
			return this;
		}
		return withMoles(moles + change);
	}

	public boolean equalsIgnoreMoles(Compound other) {
		if (other == null) {
			return false;
		}
		if (atoms.size() != other.atoms.size() || bonds.length != other.bonds.length) {
			return false;
		}
		List<Holder<Element>> sortedAtoms = atoms.stream().sorted(Comparator.comparingInt(Object::hashCode)).toList();
		List<Holder<Element>> otherSortedAtoms = other.atoms.stream().sorted(Comparator.comparingInt(Object::hashCode)).toList();
		Bond[] sortedBonds = Arrays.copyOf(bonds, bonds.length);
		Arrays.sort(sortedBonds, Comparator.comparingInt(Objects::hashCode));
		Bond[] otherSortedBonds = Arrays.copyOf(other.bonds, other.bonds.length);
		Arrays.sort(otherSortedBonds, Comparator.comparingInt(Objects::hashCode));
		return sortedAtoms.equals(otherSortedAtoms) && Arrays.equals(sortedBonds, otherSortedBonds);
	}

	public ArrayList<ReactiveSite> getReactiveSites() {
		ArrayList<ReactiveSite> reactiveSites = new ArrayList<>();
		float[] charges = getCharges();
		for (int i = 0; i < atoms.size(); i++) {
			int valency = getAvailableValency(i);
			if (valency > 0) {
				reactiveSites.add(new ReactiveSite(i, -1, -1, Math.min(valency, 3), Float.POSITIVE_INFINITY));
			}
		}
		for (int i = 0; i < bonds.length; i++) {
			Bond bond = bonds[i];
			float chargeDifference = Math.abs(charges[bond.a()] - charges[bond.b()]);
			reactiveSites.add(new ReactiveSite(bond.a(), bond.b(), i, bond.count(), chargeDifference));
			reactiveSites.add(new ReactiveSite(bond.b(), bond.a(), i, bond.count(), chargeDifference));
		}
		return reactiveSites;
	}

	public int getConjugatedBonds() {
		boolean[] piAtoms = new boolean[atoms.size()];
		for (Bond bond : bonds) {
			if (bond.count() > 1) {
				piAtoms[bond.a()] = true;
				piAtoms[bond.b()] = true;
			}
		}
		boolean[] visited = new boolean[atoms.size()];
		float maxN = 0.0f;
		for (int i = 0; i < atoms.size(); i++){
			if (visited[i] || !piAtoms[i]) {
				continue;
			}
			visited[i] = true;
			ArrayDeque<Integer> queue = new ArrayDeque<>();
			queue.add(i);
			Set<Bond> connectedBonds = new HashSet<>();
			while (!queue.isEmpty()) {
				int index = queue.removeFirst();
				for (Bond bond : bonds) {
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
