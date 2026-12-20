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
import uk.blazestone.chemistrymod.chemical.BondType;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;

public class ChemistryModBondTypeProvider extends JsonCodecProvider<BondType> {
	public ChemistryModBondTypeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, ExistingFileHelper existingFileHelper) {
		super(output, PackOutput.Target.DATA_PACK, ChemistryMod.MODID + "/bond_type", PackType.SERVER_DATA, BondType.CODEC, lookupProvider, ChemistryMod.MODID, existingFileHelper);
	}

	@Override
	protected void gather() {
		HttpClient client = HttpClient.newHttpClient();
		ChemistryMod.LOGGER.info("Fetching bond type list...");
		HttpRequest request = HttpRequest.newBuilder(URI.create("https://raw.githubusercontent.com/mat3ra/periodic-table/refs/heads/dev/element-bonds.json")).GET().build();
		HttpResponse<String> response;
		try {
			response = client.send(request, HttpResponse.BodyHandlers.ofString());
		}
		catch (IOException | InterruptedException e) {
			throw new RuntimeException("Failed to fetch bond type list", e);
		}
		client.close();
		ChemistryMod.LOGGER.info("Parsing bond type list...");
		JsonArray bondTypeList = GsonHelper.parseArray(response.body());
		int bondTypeCount = bondTypeList.size();
		ChemistryMod.LOGGER.info("Found {} bond types...", bondTypeCount);
		for (JsonElement bondTypeElement : bondTypeList) {
			JsonObject bondTypeObject = bondTypeElement.getAsJsonObject();
			JsonArray elements = bondTypeObject.getAsJsonArray("elements");
			if (elements.size() != 2) {
				throw new RuntimeException("Invalid bond type: wrong number of elements");
			}
			String a = elements.get(0).getAsString();
			String b = elements.get(1).getAsString();
			String lowerA = a.toLowerCase();
			String lowerB = b.toLowerCase();
			if (lowerA.compareTo(lowerB) > 0) {
				String temp = a;
				a = b;
				b = temp;
				temp = lowerA;
				lowerA = lowerB;
				lowerB = temp;
			}
			int order = bondTypeObject.getAsJsonPrimitive("order").getAsInt();
			float energy = bondTypeObject.getAsJsonObject("energy").getAsJsonPrimitive("value").getAsFloat() * 96.485f;
			BondType bondType = new BondType(a, b, order, energy);
			unconditional(ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, lowerA + "_" + lowerB + "_" + order), bondType);
		}
	}
}
