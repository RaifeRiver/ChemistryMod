package uk.blazestone.chemistrymod.datagen;

import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import uk.blazestone.chemistrymod.ChemistryMod;

public class ChemistryModItemModelProvider extends ItemModelProvider {
	public ChemistryModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
		super(output, ChemistryMod.MODID, existingFileHelper);
	}

	@Override
	protected void registerModels() {
		ItemModelBuilder testTubeItemModelBuilder = withExistingParent("test_tube", mcLoc("item/generated"));
		testTubeItemModelBuilder.texture("layer0", modLoc("item/test_tube_0"));
		testTubeItemModelBuilder.texture("layer1", modLoc("item/test_tube"));
		for (int i = 1; i <= 12; i++) {
			ItemModelBuilder itemModelBuilder = withExistingParent("test_tube_" + i, mcLoc("item/generated"));
			itemModelBuilder.texture("layer0", modLoc("item/test_tube_" + i));
			itemModelBuilder.texture("layer1", modLoc("item/test_tube"));
			testTubeItemModelBuilder.override().predicate(modLoc("fill_level"), i).model(itemModelBuilder).end();
		}

		ItemModelBuilder thermometerItemModelBuilder = withExistingParent("thermometer", mcLoc("item/generated"));
		thermometerItemModelBuilder.texture("layer0", modLoc("item/thermometer_0"));
		for (int i = 1; i <= 8; i++) {
			ItemModelBuilder itemModelBuilder = withExistingParent("thermometer_" + i, mcLoc("item/generated"));
			itemModelBuilder.texture("layer0", modLoc("item/thermometer_" + i));
			thermometerItemModelBuilder.override().predicate(modLoc("temperature"), i).model(itemModelBuilder).end();
		}
	}
}
