package uk.blazestone.chemistrymod.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.chemical.Mixture;
import uk.blazestone.chemistrymod.item.TestTubeItem;
import uk.blazestone.chemistrymod.item.ThermometerItem;
import uk.blazestone.chemistrymod.item.component.MixtureComponent;
import uk.blazestone.chemistrymod.util.Temperature;

import java.util.ArrayList;

@SuppressWarnings("unused")
public class ChemistryModItems {
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChemistryMod.MODID);

	public static final DeferredItem<BlockItem> BEAKER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("beaker", ChemistryModBlocks.BEAKER_BLOCK);

	public static final DeferredItem<ThermometerItem> THERMOMETER_ITEM = ITEMS.registerItem("thermometer", ThermometerItem::new);

	public static final DeferredItem<TestTubeItem> TEST_TUBE_ITEM = ITEMS.register("test_tube", () -> new TestTubeItem(new Item.Properties().component(ChemistryModDataComponents.MIXTURE_DATA_COMPONENT.get(), new MixtureComponent(new Mixture(new ArrayList<>(), Temperature.celsiusToKelvin(20.0f)))).stacksTo(1)));
}
