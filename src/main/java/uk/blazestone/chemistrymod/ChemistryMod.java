package uk.blazestone.chemistrymod;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.MainThreadPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;
import uk.blazestone.chemistrymod.command.ChemistryModCommand;
import uk.blazestone.chemistrymod.datagen.ChemistryModBondTypeProvider;
import uk.blazestone.chemistrymod.datagen.ChemistryModElementProvider;
import uk.blazestone.chemistrymod.network.SubvoxelChunkPayload;
import uk.blazestone.chemistrymod.registry.*;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelChunk;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = ChemistryMod.MODID)
@Mod(ChemistryMod.MODID)
public class ChemistryMod {
	public static final String MODID = "chemistrymod";

	public static final Logger LOGGER = LogUtils.getLogger();

	public ChemistryMod(IEventBus modEventBus) {
		ChemistryModAttachmentTypes.ATTACHMENT_TYPES.register(modEventBus);
		ChemistryModBlocks.BLOCKS.register(modEventBus);
		ChemistryModBlockEntityTypes.BLOCK_ENTITY_TYPES.register(modEventBus);
		ChemistryModDataComponents.DATA_COMPONENTS.register(modEventBus);
		ChemistryModItems.ITEMS.register(modEventBus);
		ChemistryModCreativeModeTabs.CREATIVE_MODE_TABS.register(modEventBus);
	}

	@SubscribeEvent
	public static void gatherData(GatherDataEvent event) {
		DataGenerator generator = event.getGenerator();
		PackOutput output = generator.getPackOutput();
		CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();
		ExistingFileHelper existingFileHelper = event.getExistingFileHelper();

		generator.addProvider(true, new ChemistryModBondTypeProvider(output, lookupProvider, existingFileHelper));
		generator.addProvider(true, new ChemistryModElementProvider(output, lookupProvider, existingFileHelper));
	}

	@SubscribeEvent
	public static void registerCommands(RegisterCommandsEvent event) {
		ChemistryModCommand.register(event);
	}

	@SubscribeEvent
	public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar payloadRegistrar = event.registrar("1");
		payloadRegistrar.playToClient(SubvoxelChunkPayload.TYPE, SubvoxelChunkPayload.STREAM_CODEC, new MainThreadPayloadHandler<>(SubvoxelChunkPayload::handlePayload));
	}

	@SubscribeEvent
	public static void onChunkWatch(ChunkWatchEvent.Sent event) {
		LevelChunk chunk = event.getChunk();
		if (chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
			SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
			VerticalSubvoxelChunk[] verticalChunks = subvoxelChunk.getVerticalChunks();
			for (int i = 0; i < verticalChunks.length; i++) {
				PacketDistributor.sendToPlayer(event.getPlayer(), new SubvoxelChunkPayload(verticalChunks[i], i, chunk.getPos()));
			}
		}
	}
}
