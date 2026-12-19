package uk.blazestone.chemistrymod.block;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;
import uk.blazestone.chemistrymod.registry.ChemistryModBlockEntityTypes;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class BeakerBlock extends Block implements EntityBlock {
	private static final VoxelShape SHAPE = Shapes.join(Block.box(3, 0, 3, 13, 12, 13), Block.box(4, 1, 4, 12, 12, 12), BooleanOp.ONLY_FIRST);

	public BeakerBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos blockPos, BlockState blockState) {
		return new BeakerBlockEntity(blockPos, blockState);
	}

	@SuppressWarnings("unchecked")
	private static <E extends BlockEntity, A extends BlockEntity> @Nullable BlockEntityTicker<A> createTickerHelper(BlockEntityType<A> type, BlockEntityType<E> checkedType, BlockEntityTicker<? super E> ticker) {
		return type == checkedType ? (BlockEntityTicker<A>) ticker : null;
	}

	@Override
	public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
		return createTickerHelper(blockEntityType, ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get(), BeakerBlockEntity::tick);
	}
}
