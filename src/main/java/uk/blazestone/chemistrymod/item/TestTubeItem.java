package uk.blazestone.chemistrymod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.jetbrains.annotations.NotNull;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.chemical.Compound;
import uk.blazestone.chemistrymod.chemical.Mixture;
import uk.blazestone.chemistrymod.item.component.MixtureComponent;
import uk.blazestone.chemistrymod.registry.ChemistryModDataComponents;
import uk.blazestone.chemistrymod.registry.ChemistryModItems;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
public class TestTubeItem extends Item {
	public TestTubeItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack itemStack, TooltipContext tooltipContext, List<Component> components, TooltipFlag tooltipFlag) {
		MixtureComponent mixtureComponent = itemStack.get(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT);
		if (mixtureComponent == null) {
			return;
		}
		for (Compound compound : mixtureComponent.mixture().compounds()) {
			components.add(Component.literal(compound.getFormula()).withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	public @NotNull InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (!(player instanceof ServerPlayer)) {
			return InteractionResult.PASS;
		}
		if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BeakerBlockEntity beakerBlockEntity) {
			ItemStack itemStack = context.getItemInHand();
			Mixture blockMixture = beakerBlockEntity.getMixture();
			MixtureComponent itemMixtureComponent = itemStack.get(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT);
			if (itemMixtureComponent == null) {
				return InteractionResult.PASS;
			}
			Mixture itemMixture = itemMixtureComponent.mixture();
			float transferVolume = player.isCrouching() ? -0.01f : 0.01f;
			transferVolume = blockMixture.getMaxTransfer(0.15625f, transferVolume);
			transferVolume = -itemMixture.getMaxTransfer(0.1f, -transferVolume);
			beakerBlockEntity.setMixture(blockMixture.withTransfer(itemMixture, transferVolume));
			itemStack.set(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT, new MixtureComponent(itemMixture.withTransfer(blockMixture, -transferVolume)));
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	public static void registerItemRenderProperties() {
		ItemProperties.register(ChemistryModItems.TEST_TUBE_ITEM.get(), ResourceLocation.fromNamespaceAndPath(ChemistryMod.MODID, "fill_level"), (itemStack, level, entity, seed) -> {
			MixtureComponent mixtureComponent = itemStack.get(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT);
			if (mixtureComponent == null) {
				return 0.0f;
			}
			return Math.round(mixtureComponent.mixture().getVolume() / 0.1f * 11.0f);
		});
	}

	public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
		event.register((itemStack, index) -> {
			if (index == 0) {
				MixtureComponent mixtureComponent = itemStack.get(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT);
				if (mixtureComponent != null) {
					int colour = 0;
					for (Compound compound : mixtureComponent.mixture().compounds()) {
						colour ^= compound.elements().hashCode();
					}
					return colour;
				}
				return 0x00FFFFFF;
			}
			return 0xFFFFFFFF;
		}, ChemistryModItems.TEST_TUBE_ITEM);
	}
}
