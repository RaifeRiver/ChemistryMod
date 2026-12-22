package uk.blazestone.chemistrymod;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;
import uk.blazestone.chemistrymod.command.ChemistryModCommand;
import uk.blazestone.chemistrymod.datagen.ChemistryModBondTypeProvider;
import uk.blazestone.chemistrymod.datagen.ChemistryModElementProvider;
import uk.blazestone.chemistrymod.registry.*;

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
}
