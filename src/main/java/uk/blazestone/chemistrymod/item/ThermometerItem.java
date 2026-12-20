package uk.blazestone.chemistrymod.item;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.util.Temperature;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class ThermometerItem extends Item {
	public ThermometerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BeakerBlockEntity beakerBlockEntity) {
			serverPlayer.displayClientMessage(Component.translatable("item." + ChemistryMod.MODID + ".thermometer.temperature", String.format("%.1f", Temperature.kelvinToCelsius(beakerBlockEntity.getMixture().getTemperature()))), true);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
