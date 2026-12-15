package uk.blazestone.chemistrymod.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import uk.blazestone.chemistrymod.ChemistryModBlockEntityTypes;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
public class BeakerBlockEntity extends BlockEntity {
	private float mFillLevel = 0;

	public BeakerBlockEntity(BlockPos pos, BlockState blockState) {
		super(ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get(), pos, blockState);
	}

	public float getFillLevel() {
		return mFillLevel;
	}

	public void setFillLevel(float fillLevel) {
		mFillLevel = fillLevel;
		setChanged();
	}

	@Override
	protected void loadAdditional(CompoundTag compoundTag, HolderLookup.Provider registries) {
		super.loadAdditional(compoundTag, registries);
		mFillLevel = compoundTag.getFloat("fillLevel");
	}

	@Override
	protected void saveAdditional(CompoundTag compoundTag, HolderLookup.Provider registries) {
		super.saveAdditional(compoundTag, registries);
		compoundTag.putFloat("fillLevel", mFillLevel);
	}

	@Override
	public @NotNull CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return super.saveWithoutMetadata(registries);
	}
}
