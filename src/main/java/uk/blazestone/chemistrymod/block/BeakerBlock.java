package uk.blazestone.chemistrymod.block;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import uk.blazestone.chemistrymod.ChemistryModBlockEntityTypes;
import uk.blazestone.chemistrymod.blockentity.BeakerBlockEntity;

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

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		level.getBlockEntity(pos, ChemistryModBlockEntityTypes.BEAKER_BLOCK_ENTITY_TYPE.get()).ifPresent((blockEntity) -> blockEntity.setFillLevel(blockEntity.getFillLevel() + (player.isCrouching() ? -0.1f : 0.1f)));
		return InteractionResult.CONSUME;
	}
}
