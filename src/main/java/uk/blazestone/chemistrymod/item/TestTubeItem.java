package uk.blazestone.chemistrymod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.NotNull;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.element.Element;
import uk.blazestone.chemistrymod.item.component.ElementComponent;
import uk.blazestone.chemistrymod.registry.ChemistryModDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
public class TestTubeItem extends Item {
	public TestTubeItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack itemStack, TooltipContext tooltipContext, List<Component> components, TooltipFlag tooltipFlag) {
		ElementComponent elementComponent = itemStack.get(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT);
		if (elementComponent == null || elementComponent.volume() == 0.0f) {
			return;
		}
		Holder<Element> element = elementComponent.element().orElse(null);
		if (element == null) {
			return;
		}
		components.add(Component.literal(element.value().symbol()).withStyle(ChatFormatting.GRAY));
	}

	@Override
	public @NotNull InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BeakerBlockEntity beakerBlockEntity) {
			ItemStack itemStack = context.getItemInHand();
			ElementComponent blockElement = beakerBlockEntity.getElement();
			ElementComponent itemElement = itemStack.get(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT);
			if (itemElement == null) {
				return InteractionResult.PASS;
			}
			if (player.isCrouching()) {
				if (blockElement.volume() != 0 && blockElement.element().isPresent()) {
					if (itemElement.volume() == 0 || itemElement.element().isEmpty()) {
						float transferred = Math.min(0.01f, blockElement.volume());
						beakerBlockEntity.setElement(new ElementComponent(blockElement.element(), blockElement.volume() - transferred));
						itemStack.set(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT, new ElementComponent(blockElement.element(), itemElement.volume() + transferred));
					}
					else if (blockElement.element().get() == itemElement.element().get()) {
						float transferred = Math.min(Math.min(0.01f, 0.1f - itemElement.volume()), blockElement.volume());
						beakerBlockEntity.setElement(new ElementComponent(blockElement.element(), blockElement.volume() - transferred));
						itemStack.set(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT, new ElementComponent(blockElement.element(), itemElement.volume() + transferred));
					}
				}
			}
			else if (itemElement.volume() > 0 && itemElement.element().isPresent()) {
				if (blockElement.volume() == 0 || blockElement.element().isEmpty()) {
					float transferred = Math.min(0.01f, itemElement.volume());
					beakerBlockEntity.setElement(new ElementComponent(itemElement.element(), transferred));
					itemStack.set(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT, new ElementComponent(itemElement.element(), itemElement.volume() - transferred));
				}
				else if (blockElement.element().get() == itemElement.element().get()) {
					float transferred = Math.min(Math.min(0.01f, 0.15625f - blockElement.volume()), itemElement.volume());
					beakerBlockEntity.setElement(new ElementComponent(itemElement.element(), blockElement.volume() + transferred));
					itemStack.set(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT, new ElementComponent(itemElement.element(), itemElement.volume() - transferred));
				}
			}
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}
}
