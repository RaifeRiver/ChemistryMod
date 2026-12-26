package uk.blazestone.chemistrymod.client.item;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.chemical.Mixture;
import uk.blazestone.chemistrymod.item.ThermometerItem;
import uk.blazestone.chemistrymod.registry.ChemistryModItems;
import uk.blazestone.chemistrymod.util.Temperature;

public class ClientThermometerItem {
	public static void registerItemRenderProperties() {
		ItemProperties.register(ChemistryModItems.THERMOMETER_ITEM.get(), ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "temperature"), (itemStack, level, entity, seed) -> {
			if (level == null || !(entity instanceof Player player)) {
				return 0.0f;
			}
			BlockHitResult blockHitResult = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
			float temperature = Temperature.celsiusToKelvin(20.0f);
			if (blockHitResult.getType() == HitResult.Type.BLOCK && level.getBlockEntity(blockHitResult.getBlockPos()) instanceof BeakerBlockEntity beakerBlockEntity) {
				Mixture mixture = beakerBlockEntity.getMixture();
				if (mixture.getMass() != 0.0f) {
					temperature = mixture.getTemperature();
				}
			}
			return (float) Math.floor((Math.clamp(temperature, ThermometerItem.MIN_TEMPERATURE, ThermometerItem.MAX_TEMPERATURE) - ThermometerItem.MIN_TEMPERATURE) / (ThermometerItem.MAX_TEMPERATURE - ThermometerItem.MIN_TEMPERATURE) * 9.0f);
		});
	}
}
