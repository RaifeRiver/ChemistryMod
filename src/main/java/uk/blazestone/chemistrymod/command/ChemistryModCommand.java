package uk.blazestone.chemistrymod.command;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.ColumnPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import uk.blazestone.chemistrymod.ChemistryMod;
import uk.blazestone.chemistrymod.registry.ChemistryModAttachmentTypes;
import uk.blazestone.chemistrymod.subvoxel.SVONode;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelChunk;
import uk.blazestone.chemistrymod.subvoxel.SubvoxelSimulator;
import uk.blazestone.chemistrymod.subvoxel.VerticalSubvoxelChunk;

import java.util.Arrays;

public class ChemistryModCommand {
	public static void register(RegisterCommandsEvent event) {
		event.getDispatcher().register(Commands.literal(ChemistryMod.MODID)
			.then(Commands.literal("subvoxel")
				.then(Commands.literal("set")
					.then(Commands.argument("chunk_pos", ColumnPosArgument.columnPos())
						.then(Commands.argument("subvoxel_pos", BlockPosArgument.blockPos())
							.requires((source) -> source.hasPermission(2)).executes((context) -> {
								ColumnPos chunkPos = ColumnPosArgument.getColumnPos(context, "chunk_pos");
								BlockPos blockPos = BlockPosArgument.getBlockPos(context, "subvoxel_pos");
								ServerLevel level = context.getSource().getLevel();
								LevelChunk chunk = level.getChunk(chunkPos.x(), chunkPos.z());
								if (!chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
									chunk.setData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE, new SubvoxelChunk((level.getHeight() + 15) / 16));
								}
								SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
								SVONode node = new SVONode();
								node.setLeafNode(true);
								node.setFirstChildIndex(1);
								node.setActive(true);
								subvoxelChunk.getVerticalChunks()[blockPos.getY() / (16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL)].setNode(blockPos.getX(), blockPos.getY() % (16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL), blockPos.getZ(), node);
								subvoxelChunk.updateAttachment(level, chunk);
								return Command.SINGLE_SUCCESS;
							})
						)
					)
				)
				.then(Commands.literal("clear")
					.then(Commands.argument("chunk_pos", ColumnPosArgument.columnPos())
						.requires((source) -> source.hasPermission(2)).executes((context) -> {
							ColumnPos chunkPos = ColumnPosArgument.getColumnPos(context, "chunk_pos");
							ServerLevel level = context.getSource().getLevel();
							LevelChunk chunk = level.getChunk(chunkPos.x(), chunkPos.z());
							if (chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
								SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
								Arrays.setAll(subvoxelChunk.getVerticalChunks(), (index) -> new VerticalSubvoxelChunk());
								subvoxelChunk.updateAttachment(level, chunk);
							}
							return Command.SINGLE_SUCCESS;
						})
					)
					.then(Commands.literal("all")
						.requires((source) -> source.hasPermission(2)).executes((context) -> {
							ServerLevel level = context.getSource().getLevel();
							for (ChunkPos chunkPos : SubvoxelSimulator.LOADED_CHUNKS.get(level.dimension())) {
								LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
								if (chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
									SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
									Arrays.setAll(subvoxelChunk.getVerticalChunks(), (index) -> new VerticalSubvoxelChunk());
									subvoxelChunk.updateAttachment(level, chunk);
								}
							}
							return Command.SINGLE_SUCCESS;
						})
					)
				)
				.then(Commands.literal("fill")
					.then(Commands.argument("chunk_pos", ColumnPosArgument.columnPos())
						.then(Commands.argument("start_pos", BlockPosArgument.blockPos())
							.then(Commands.argument("end_pos", BlockPosArgument.blockPos())
								.requires((source) -> source.hasPermission(2)).executes((context) -> {
									ColumnPos chunkPos = ColumnPosArgument.getColumnPos(context, "chunk_pos");
									BlockPos startPos = BlockPosArgument.getBlockPos(context, "start_pos");
									BlockPos endPos = BlockPosArgument.getBlockPos(context, "end_pos");
									ServerLevel level = context.getSource().getLevel();
									LevelChunk chunk = level.getChunk(chunkPos.x(), chunkPos.z());
									if (!chunk.hasData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE)) {
										chunk.setData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE, new SubvoxelChunk((level.getHeight() + 15) / 16));
									}
									SubvoxelChunk subvoxelChunk = chunk.getData(ChemistryModAttachmentTypes.SUBVOXEL_CHUNK_ATTACHMENT_TYPE);
									for (int x = startPos.getX(); x <= endPos.getX(); x++) {
										for (int y = startPos.getY(); y <= endPos.getY(); y++) {
											for (int z = startPos.getZ(); z <= endPos.getZ(); z++) {
												SVONode node = new SVONode();
												node.setLeafNode(true);
												node.setFirstChildIndex(1);
												node.setActive(true);
												subvoxelChunk.getVerticalChunks()[y / (16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL)].setNode(x, y % (16 * VerticalSubvoxelChunk.SUBVOXELS_PER_VOXEL), z, node);
											}
										}
									}
									subvoxelChunk.updateAttachment(level, chunk);
									return Command.SINGLE_SUCCESS;
								})
							)
						)
					)
				)
			)
		);
	}
}
