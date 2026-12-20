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
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@EventBusSubscriber(modid = ChemistryMod.MODID)
public record Compound(Integer[] atoms, Bond[] bonds, String name, float absorption) {
	public static final Codec<Compound> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.INT.listOf().xmap((list) -> list.toArray(Integer[]::new), Arrays::asList).fieldOf("atoms").forGetter(Compound::atoms),
			Bond.CODEC.listOf().xmap((list) -> list.toArray(Bond[]::new), Arrays::asList).fieldOf("bonds").forGetter(Compound::bonds),
			Codec.STRING.fieldOf("name").forGetter(Compound::name),
			Codec.FLOAT.fieldOf("absorption").forGetter(Compound::absorption)
	).apply(instance, Compound::new));

	public static final StreamCodec<ByteBuf, Compound> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.INT.apply(ByteBufCodecs.list()).map((list) -> list.toArray(Integer[]::new), Arrays::asList), Compound::atoms,
			Bond.STREAM_CODEC.apply(ByteBufCodecs.list()).map((list) -> list.toArray(Bond[]::new), Arrays::asList), Compound::bonds,
			ByteBufCodecs.STRING_UTF8, Compound::name,
			ByteBufCodecs.FLOAT, Compound::absorption,
			Compound::new
	);

	private static final ConcurrentHashMap<String, Compound> COMPOUND_CACHE = new ConcurrentHashMap<>();
	private static final BlockingQueue<String> REQUEST_QUEUE = new LinkedBlockingQueue<>();
	public static final Pattern SPECTRA_WAVELENGTH_PATTERN = Pattern.compile("(\\d+) NM");
	private static ExecutorService executorService;

	@SubscribeEvent
	public static void onCommonSetup(FMLCommonSetupEvent event) {
		executorService = Executors.newSingleThreadExecutor();
		executorService.submit(() -> {
			try (HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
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
						JsonObject propertyObject = properties.get(0).getAsJsonObject();
						String name = propertyObject.getAsJsonPrimitive("Title").getAsString();
						int cid = propertyObject.getAsJsonPrimitive("CID").getAsInt();
						Graph graph = Graph.fromSmiles(smiles);
						ArrayList<Integer> atoms = new ArrayList<>();
						for (Atom atom : graph.atoms()) {
							atoms.add(atom.element().atomicNumber());
						}
						ArrayList<Bond> bonds = new ArrayList<>();
						for (Edge edge : graph.edges()) {
							bonds.add(new Bond(edge.either(), edge.other(edge.either()), edge.bond().order()));
						}
						HttpRequest spectraRequest = HttpRequest.newBuilder(URI.create("https://pubchem.ncbi.nlm.nih.gov/rest/pug_view/data/compound/" + cid + "/JSON?heading=UV+Spectra")).GET().build();
						HttpResponse<String> spectraResponse = httpClient.send(spectraRequest, HttpResponse.BodyHandlers.ofString());
						System.out.println(spectraRequest + " " + spectraResponse);
						float absorption = 0.0f;
						if (spectraResponse.statusCode() == 200) {
							JsonObject spectraResponseObject = GsonHelper.parse(spectraResponse.body());
							JsonObject recordObject = spectraResponseObject.getAsJsonObject("Record");
							JsonArray sections = recordObject.getAsJsonArray("Section");
							JsonObject section = sections.get(0).getAsJsonObject();
							JsonObject sectionContents = section.getAsJsonArray("Section").get(0).getAsJsonObject();
							JsonObject information = sectionContents.getAsJsonArray("Information").get(0).getAsJsonObject();
							String value = information.getAsJsonObject("Value").getAsJsonArray("StringWithMarkup").get(0).getAsJsonObject().getAsJsonPrimitive("String").getAsString();
							Matcher valueMatcher = SPECTRA_WAVELENGTH_PATTERN.matcher(value);
							if (valueMatcher.find()) {
								absorption = Float.parseFloat(valueMatcher.group(1));
							}
						}
						Compound compound = new Compound(atoms.toArray(Integer[]::new), bonds.toArray(Bond[]::new), name, absorption);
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
					catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
					catch (Exception e) {
						ChemistryMod.LOGGER.error("Error fetching and parsing compound data", e);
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
		return new Compound(new Integer[] {element.protonNumber()}, new Bond[0], element.name(), 0);
	}
}
