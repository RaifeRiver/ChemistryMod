package uk.blazestone.chemistrymod.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import uk.blazestone.chemistrymod.chemical.Mixture;
import uk.blazestone.chemistrymod.registry.ChemistryModBlockEntityTypes;
import uk.blazestone.chemistrymod.util.Temperature;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;

@ParametersAreNonnullByDefault
public class BeakerBlockEntity extends BlockEntity {
	private Mixture mMixture;

	public BeakerBlockEntity(BlockPos pos, BlockState blockState) {
		super(ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get(), pos, blockState);

		mMixture = new Mixture(new ArrayList<>(), 0.0f);
	}

	public Mixture getMixture() {
		return mMixture;
	}

	public void setMixture(Mixture mixture) {
		mMixture = mixture;
		updateData();
	}

	@Override
	protected void loadAdditional(CompoundTag compoundTag, HolderLookup.Provider registries) {
		super.loadAdditional(compoundTag, registries);
		Mixture.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), compoundTag.get("mixture")).result().ifPresent((decoded) -> mMixture = decoded);
	}

	@Override
	protected void saveAdditional(CompoundTag compoundTag, HolderLookup.Provider registries) {
		super.saveAdditional(compoundTag, registries);
		Mixture.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), mMixture).result().ifPresent((encoded) -> compoundTag.put("mixture", encoded));
	}

	@Override
	public @NotNull CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	private void updateData() {
		setChanged();
		if (level != null && !level.isClientSide) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void tick() {
		if (level == null || level.isClientSide) {
			return;
		}
		float sourceTemperature;
		BlockState blockUnder = level.getBlockState(worldPosition.below());
		if (blockUnder.getFluidState().is(FluidTags.LAVA)) {
			sourceTemperature = 1000.0f;
		}
		else if (blockUnder.is(BlockTags.FIRE)) {
			sourceTemperature = 1000.0f;
		}
		else if (blockUnder.is(BlockTags.CAMPFIRES)) {
			sourceTemperature = 600.0f;
		}
		else if (blockUnder.is(BlockTags.ICE)) {
			sourceTemperature = -20.0f;
		}
		else {
			sourceTemperature = 20.0f;
		}
		sourceTemperature = Temperature.celsiusToKelvin(sourceTemperature);
		float temperatureDifference = sourceTemperature - mMixture.getTemperature();
		if (temperatureDifference > 0.0f && mMixture.getTemperature() < sourceTemperature) {
			mMixture = mMixture.withThermalEnergyChange(0.00001f * temperatureDifference);
			if (mMixture.getTemperature() > sourceTemperature) {
				mMixture = mMixture.withTemperature(sourceTemperature);
			}
		}
		else if (temperatureDifference < 0.0f && mMixture.getTemperature() > sourceTemperature) {
			mMixture = mMixture.withThermalEnergyChange(0.00001f * temperatureDifference);
			if (mMixture.getTemperature() < sourceTemperature) {
				mMixture = mMixture.withTemperature(sourceTemperature);
			}
		}
		mMixture = mMixture.withUpdate(0.05f);
		if (Temperature.kelvinToCelsius(mMixture.getTemperature()) > 300.0f) {
			level.explode(null, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 3.0f, Level.ExplosionInteraction.BLOCK);
		}
		updateData();
	}

	@SuppressWarnings("unused")
	public static void tick(Level level, BlockPos pos, BlockState state, BeakerBlockEntity blockEntity) {
		blockEntity.tick();
	}
}
