package uk.blazestone.chemistrymod.datagen;

import com.google.gson.JsonArray;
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
		HttpRequest request = HttpRequest.newBuilder(URI.create("https://periodicbubbles.com/api/elements.json")).GET().build();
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
		int elementCount = elementsJson.getAsJsonPrimitive("count").getAsInt();
		ChemistryMod.LOGGER.info("Found {} elements", elementCount);
		for (int i = 0; i < elementCount; i++) {
			JsonObject elementOverview = elements.get(i).getAsJsonObject();
			String name = elementOverview.getAsJsonPrimitive("name").getAsString();
			ChemistryMod.LOGGER.debug("Fetching element {}", name.toLowerCase());
			String api = elementOverview.getAsJsonPrimitive("api").getAsString();
			HttpRequest elementRequest = HttpRequest.newBuilder(URI.create(api)).GET().build();
			HttpResponse<String> elementResponse;
			try {
				elementResponse = client.send(elementRequest, HttpResponse.BodyHandlers.ofString());
			}
			catch (IOException | InterruptedException e) {
				throw new RuntimeException("Failed to fetch element", e);
			}
			JsonObject element = GsonHelper.parse(elementResponse.body());
			String slug = element.getAsJsonPrimitive("slug").getAsString();
			String symbol = element.getAsJsonPrimitive("symbol").getAsString();
			int protonNumber = element.getAsJsonPrimitive("number").getAsInt();
			float massNumber = element.getAsJsonPrimitive("atomic_mass").getAsFloat();
			float heatCapacity = element.get("molar_heat").isJsonNull() ? 0 : element.getAsJsonPrimitive("molar_heat").getAsFloat();
			float electronegativity = element.get("electronegativity_pauling").isJsonNull() ? 0 : element.getAsJsonPrimitive("electronegativity_pauling").getAsFloat();
			int valency;
			if (slug.equals("helium")) {
				valency = 0;
			}
			else {
				JsonArray shells = element.getAsJsonArray("shells");
				int outerElectrons = shells.get(shells.size() - 1).getAsInt();
				valency = outerElectrons < 5 ? outerElectrons : Math.max(0, 8 - outerElectrons);
			}
			float bondEnergy = 0.0f; // TODO
			unconditional(ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, slug), new Element(name, symbol, protonNumber, massNumber, heatCapacity, electronegativity, valency, bondEnergy));
		}
		client.close();
		ChemistryMod.LOGGER.info("Finished generating elements");
	}
}
