package uk.blazestone.chemistrymod.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.item.TestTubeItem;
import uk.blazestone.chemistrymod.item.component.ElementComponent;

import java.util.Optional;

@SuppressWarnings("unused")
public class ChemistryModItems {
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChemistryMod.MODID);

	public static final DeferredItem<BlockItem> BEAKER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("beaker", ChemistryModBlocks.BEAKER_BLOCK);

	public static final DeferredItem<TestTubeItem> TEST_TUBE_ITEM = ITEMS.register("test_tube", () -> new TestTubeItem(new Item.Properties().component(ChemistryModDataComponents.ELEMENT_DATA_COMPONENT.get(), new ElementComponent(Optional.empty(), 0.0f)).stacksTo(1)));
}
