package uk.blazestone.chemistrymod.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import uk.blazestone.chemistrymod.item.component.ElementComponent;
import uk.blazestone.chemistrymod.registry.ChemistryModBlockEntityTypes;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
public class BeakerBlockEntity extends BlockEntity {
	private ElementComponent mElement;

	public BeakerBlockEntity(BlockPos pos, BlockState blockState) {
		super(ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get(), pos, blockState);

		mElement = new ElementComponent(Optional.empty(), 0.0f);
	}

	public ElementComponent getElement() {
		return mElement;
	}

	public void setElement(ElementComponent element) {
		mElement = element;
		setChanged();
	}

	@Override
	protected void loadAdditional(CompoundTag compoundTag, HolderLookup.Provider registries) {
		super.loadAdditional(compoundTag, registries);
		ElementComponent.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), mElement).result().ifPresent((encoded) -> compoundTag.put("element", encoded));
	}

	@Override
	protected void saveAdditional(CompoundTag compoundTag, HolderLookup.Provider registries) {
		super.saveAdditional(compoundTag, registries);
		ElementComponent.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), compoundTag.get("element")).result().ifPresent((decoded) -> mElement = decoded);
	}

	@Override
	public @NotNull CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return super.saveWithoutMetadata(registries);
	}
}
