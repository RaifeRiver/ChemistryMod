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
import java.util.concurrent.CompletableFuture;

public class ChemistryModElementProvider extends JsonCodecProvider<Element> {
	public ChemistryModElementProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
		super(output, PackOutput.Target.DATA_PACK, ChemistryMod.MODID + "/element", PackType.SERVER_DATA, Element.CODEC, lookupProvider, ChemistryMod.MODID, existingFileHelper);
	}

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
			float heatCapacity = elementObject.get("molar_heat").isJsonNull() ? 0 : elementObject.getAsJsonPrimitive("molar_heat").getAsFloat();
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
