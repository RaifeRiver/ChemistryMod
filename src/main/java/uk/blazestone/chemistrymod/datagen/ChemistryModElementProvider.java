package uk.blazestone.chemistrymod.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.JsonCodecProvider;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.chemical.Element;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class ChemistryModElementProvider extends JsonCodecProvider<Element> {
	public ChemistryModElementProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
		super(output, PackOutput.Target.DATA_PACK, ChemistryMod.MODID + "/element", PackType.SERVER_DATA, Element.CODEC, lookupProvider, ChemistryMod.MODID, existingFileHelper);
	}

	public static Map<Integer, Float> MISSING_HEAT_CAPACITIES = Map.ofEntries(
			Map.entry(2, 20.78f),
			Map.entry(7, 14.562f),
			Map.entry(8, 14.689f),
			Map.entry(9, 15.652f),
			Map.entry(10, 20.79f),
			Map.entry(17, 16.975f),
			Map.entry(18, 20.85f),
			Map.entry(35, 37.845f),
			Map.entry(36, 20.95f),
			Map.entry(53, 27.22f),
			Map.entry(54, 21.01f),
			Map.entry(61, 27.3f),
			Map.entry(85, 26.5f),
			Map.entry(86, 20.768f),
			Map.entry(87, 32.5f),
			Map.entry(88, 28.0f),
			Map.entry(91, 27.6f),
			Map.entry(96, 27.7f),
			Map.entry(97, 27.8f),
			Map.entry(98, 27.8f),
			Map.entry(99, 26.5f),
			Map.entry(100, 26.5f),
			Map.entry(101, 26.5f),
			Map.entry(102, 26.5f),
			Map.entry(103, 27.0f),
			Map.entry(104, 26.0f),
			Map.entry(105, 25.0f),
			Map.entry(106, 24.5f),
			Map.entry(107, 25.6f),
			Map.entry(108, 25.0f),
			Map.entry(109, 25.3f),
			Map.entry(110, 26.0f),
			Map.entry(111, 26.0f),
			Map.entry(112, 28.0f),
			Map.entry(113, 26.5f),
			Map.entry(114, 27.5f),
			Map.entry(115, 26.0f),
			Map.entry(116, 27.0f),
			Map.entry(117, 24.9f),
			Map.entry(118, 32.0f)
	);

	@Override
	protected void gather() {
		HttpClient client = HttpClient.newHttpClient();
		ChemistryMod.LOGGER.info("Fetching element list...");
		HttpRequest request = HttpRequest.newBuilder(URI.create("https://raw.githubusercontent.com/Bowserinator/Periodic-Table-JSON/refs/heads/master/PeriodicTableJSON.json")).GET().build();
		HttpResponse<String> response;
		try {
			response = client.send(request, HttpResponse.BodyHandlers.ofString());
		}
		catch (IOException | InterruptedException e) {
			throw new RuntimeException("Failed to fetch element list", e);
		}
		ChemistryMod.LOGGER.info("Parsing element list...");
		JsonObject elementsJson = GsonHelper.parse(response.body());
		JsonArray elements = elementsJson.getAsJsonArray("elements");
		ChemistryMod.LOGGER.info("Found {} elements", elements.size());
		for (JsonElement elementElement : elements) {
			JsonObject elementObject = elementElement.getAsJsonObject();
			int protonNumber = elementObject.getAsJsonPrimitive("number").getAsInt();
			if (protonNumber > 118) {
				continue;
			}
			String name = elementObject.getAsJsonPrimitive("name").getAsString();
			ChemistryMod.LOGGER.debug("Found element {}", name.toLowerCase());
			String symbol = elementObject.getAsJsonPrimitive("symbol").getAsString();
			float massNumber = elementObject.getAsJsonPrimitive("atomic_mass").getAsFloat();
			float heatCapacity = elementObject.get("molar_heat").isJsonNull() ? MISSING_HEAT_CAPACITIES.getOrDefault(protonNumber, 0.0f) : elementObject.getAsJsonPrimitive("molar_heat").getAsFloat();
			float electronegativity = elementObject.get("electronegativity_pauling").isJsonNull() ? 0 : elementObject.getAsJsonPrimitive("electronegativity_pauling").getAsFloat();
			int valency;
			if (protonNumber == 2) {
				valency = 0;
			}
			else {
				JsonArray shells = elementObject.getAsJsonArray("shells");
				int outerElectrons = shells.get(shells.size() - 1).getAsInt();
				valency = outerElectrons < 5 ? outerElectrons : Math.max(0, 8 - outerElectrons);
			}
			unconditional(ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, name.toLowerCase()), new Element(name, symbol, protonNumber, massNumber, heatCapacity, electronegativity, valency));
		}
		client.close();
		ChemistryMod.LOGGER.info("Finished generating elements");
	}
}
