package uk.blazestone.chemistrymod.chemical;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.GsonHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import uk.ac.ebi.beam.*;
import uk.blazestone.chemistrymod.ChemistryMod;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.*;

@EventBusSubscriber(modid = ChemistryMod.MODID)
public record Compound(Integer[] atoms, Bond[] bonds, String name) {
	public static final Codec<Compound> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.INT.listOf().xmap((list) -> list.toArray(Integer[]::new), Arrays::asList).fieldOf("atoms").forGetter(Compound::atoms),
			Bond.CODEC.listOf().xmap((list) -> list.toArray(Bond[]::new), Arrays::asList).fieldOf("bonds").forGetter(Compound::bonds),
			Codec.STRING.fieldOf("name").forGetter(Compound::name)
	).apply(instance, Compound::new));

	public static final StreamCodec<ByteBuf, Compound> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.INT.apply(ByteBufCodecs.list()).map((list) -> list.toArray(Integer[]::new), Arrays::asList), Compound::atoms,
			Bond.STREAM_CODEC.apply(ByteBufCodecs.list()).map((list) -> list.toArray(Bond[]::new), Arrays::asList), Compound::bonds,
			ByteBufCodecs.STRING_UTF8, Compound::name,
			Compound::new
	);

	private static final ConcurrentHashMap<String, Compound> COMPOUND_CACHE = new ConcurrentHashMap<>();
	private static final BlockingQueue<String> REQUEST_QUEUE = new LinkedBlockingQueue<>();
	private static ExecutorService executorService;

	@SubscribeEvent
	public static void onCommonSetup(FMLCommonSetupEvent event) {
		executorService = Executors.newSingleThreadExecutor();
		executorService.submit(() -> {
			try (HttpClient httpClient = HttpClient.newHttpClient()) {
				long lastRequestTime = 0;
				while (!Thread.currentThread().isInterrupted()) {
					try {
						String smiles = REQUEST_QUEUE.take();
						long currentTime = System.currentTimeMillis();
						if (lastRequestTime + 500 > currentTime) {
							Thread.sleep(500 - (currentTime - lastRequestTime));
						}
						lastRequestTime = currentTime;
						HttpRequest request = HttpRequest.newBuilder(URI.create("https://pubchem.ncbi.nlm.nih.gov/rest/pug/compound/smiles/property/Title/JSON?smiles=" + URLEncoder.encode(smiles, StandardCharsets.UTF_8))).build();
						HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
						if (response.statusCode() != 200) {
							ChemistryMod.LOGGER.error("Error connecting to PubChem API");
							continue;
						}
						JsonObject responseObject = GsonHelper.parse(response.body());
						JsonArray properties = responseObject.getAsJsonObject("PropertyTable").getAsJsonArray("Properties");
						String name = "Unknown";
						for (JsonElement property : properties) {
							JsonObject propertyObject = property.getAsJsonObject();
							if (propertyObject.has("Title")) {
								name = propertyObject.getAsJsonPrimitive("Title").getAsString();
							}
						}
						Graph graph = Graph.fromSmiles(smiles);
						ArrayList<Integer> atoms = new ArrayList<>();
						for (Atom atom : graph.atoms()) {
							atoms.add(atom.element().atomicNumber());
						}
						ArrayList<Bond> bonds = new ArrayList<>();
						for (Edge edge : graph.edges()) {
							bonds.add(new Bond(edge.either(), edge.other(edge.either()), edge.bond().order()));
						}
						Compound compound = new Compound(atoms.toArray(Integer[]::new), bonds.toArray(Bond[]::new), name);
						COMPOUND_CACHE.put(smiles, compound);
						DataResult<JsonElement> encoded = CODEC.encodeStart(JsonOps.INSTANCE, compound);
						encoded.ifSuccess((json) -> {
							try {
								MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
								byte[] hashBytes = messageDigest.digest(smiles.getBytes());
								String hash = HexFormat.of().formatHex(hashBytes).substring(0, 16);
								Files.writeString(FMLPaths.getOrCreateGameRelativePath(Path.of("cache", ChemistryMod.MODID, "compounds")).resolve(hash + ".json"), json.toString());
							}
							catch (IOException e) {
								ChemistryMod.LOGGER.error("Error saving cache file", e);
							}
							catch (NoSuchAlgorithmException e) {
								throw new RuntimeException("Failed to generate file hash", e);
							}
						});
					}
					catch (IOException ignored) {}
					catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
				}
			}
		});
	}

	@SubscribeEvent
	public static void onGameShuttingDown(GameShuttingDownEvent event) {
		executorService.shutdownNow();
	}

	public static String getSMILES(Integer[] atoms, Bond[] bonds) {
		GraphBuilder graphBuilder = GraphBuilder.create(atoms.length);
		for (int atom : atoms) {
			graphBuilder.add(AtomBuilder.aliphatic(uk.ac.ebi.beam.Element.ofNumber(atom)).hydrogens(0).build());
		}
		for (Bond bond : bonds) {
			switch (bond.count()) {
				case 1 -> graphBuilder.singleBond(bond.a(), bond.b());
				case 2 -> graphBuilder.doubleBond(bond.a(), bond.b());
				case 3 -> graphBuilder.add(bond.a(), bond.b(), uk.ac.ebi.beam.Bond.TRIPLE);
				default -> throw new IllegalArgumentException("Invalid bond count");
			}
		}
		Graph graph = graphBuilder.build();
		try {
			return graph.toSmiles();
		}
		catch (IOException e) {
			throw new RuntimeException("Error creating SMILES string");
		}
	}

	public static Compound loadCompound(String smiles) {
		return COMPOUND_CACHE.computeIfAbsent(smiles, (key) -> {
			String hash;
			try {
				MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
				byte[] hashBytes = messageDigest.digest(key.getBytes());
				hash = HexFormat.of().formatHex(hashBytes).substring(0, 16);
			}
			catch (NoSuchAlgorithmException e) {
				throw new RuntimeException("Failed to generate file hash", e);
			}
			Path cacheFilePath = FMLPaths.getOrCreateGameRelativePath(Path.of("cache", ChemistryMod.MODID, "compounds")).resolve(hash + ".json");
			if (Files.exists(cacheFilePath)) {
				try {
					return CODEC.parse(JsonOps.INSTANCE, GsonHelper.parse(Files.newBufferedReader(cacheFilePath))).getOrThrow((message) -> new RuntimeException("Error parsing cache file: " + message));
				}
				catch (IOException | RuntimeException ignored) {}
			}
			if (!REQUEST_QUEUE.contains(key)) {
				REQUEST_QUEUE.add(key);
			}
			return null;
		});
	}

	public static Compound fromElement(Element element) {
		return new Compound(new Integer[] {element.protonNumber()}, new Bond[0], element.name());
	}
}
