package uk.blazestone.chemistrymod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import uk.blazestone.chemistrymod.blockentity.renderer.BeakerBlockEntityRenderer;

@EventBusSubscriber(modid = ChemistryMod.MODID, value = Dist.CLIENT)
public class ChemistryModClient {
	@SubscribeEvent
	public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get(), (context) -> new BeakerBlockEntityRenderer());
	}
}
