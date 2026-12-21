package uk.blazestone.chemistrymod.item;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.chemical.Mixture;
import uk.blazestone.chemistrymod.registry.ChemistryModItems;
import uk.blazestone.chemistrymod.util.Temperature;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class ThermometerItem extends Item {
	public static final float MIN_TEMPERATURE = Temperature.celsiusToKelvin(0.0f);
	public static final float MAX_TEMPERATURE = Temperature.celsiusToKelvin(100.0f);

	public ThermometerItem(Properties properties) {
		super(properties);
	}

	@Override
	public void inventoryTick(ItemStack itemStack, Level level, Entity entity, int slotId, boolean isSelected) {
		if (!(entity instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (!isSelected && serverPlayer.getOffhandItem() != itemStack) {
			return;
		}
		BlockHitResult blockHitResult = getPlayerPOVHitResult(level, serverPlayer, ClipContext.Fluid.NONE);
		float temperature = 20.0f;
		if (blockHitResult.getType() == HitResult.Type.BLOCK && level.getBlockEntity(blockHitResult.getBlockPos()) instanceof BeakerBlockEntity beakerBlockEntity) {
			Mixture mixture = beakerBlockEntity.getMixture();
			if (mixture.getMass() != 0.0f) {
				temperature = Temperature.kelvinToCelsius(mixture.getTemperature());
			}
		}
		serverPlayer.displayClientMessage(Component.translatable("item." + ChemistryMod.MODID + ".thermometer.temperature", String.format("%.1f", temperature)), true);
	}

	public static void registerItemRenderProperties() {
		ItemProperties.register(ChemistryModItems.THERMOMETER_ITEM.get(), ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "temperature"), (itemStack, level, entity, seed) -> {
			if (level == null || !(entity instanceof Player player)) {
				return 0.0f;
			}
			BlockHitResult blockHitResult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
			float temperature = Temperature.celsiusToKelvin(20.0f);
			if (blockHitResult.getType() == HitResult.Type.BLOCK && level.getBlockEntity(blockHitResult.getBlockPos()) instanceof BeakerBlockEntity beakerBlockEntity) {
				Mixture mixture = beakerBlockEntity.getMixture();
				if (mixture.getMass() != 0.0f) {
					temperature = mixture.getTemperature();
				}
			}
			return (float) Math.floor((Math.clamp(temperature, MIN_TEMPERATURE, MAX_TEMPERATURE) - MIN_TEMPERATURE) / (MAX_TEMPERATURE - MIN_TEMPERATURE) * 9.0f);
		});
	}
}
