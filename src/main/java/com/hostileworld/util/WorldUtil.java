package com.hostileworld.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

/** Tags and small, bounded block checks. Nothing here loads a chunk. */
public final class WorldUtil {
	public static final TagKey<Item> ITEM_LOGS = itemTag("logs");
	public static final TagKey<Item> ITEM_STONE = itemTag("stone_tool_materials");

	private static final TagKey<Block> LOGS = blockTag("logs");
	private static final TagKey<Block> LEAVES = blockTag("leaves");
	private static final TagKey<Block> DIAMOND_ORES = blockTag("diamond_ores");
	private static final TagKey<Block> EMERALD_ORES = blockTag("emerald_ores");
	private static final TagKey<Block> GOLD_ORES = blockTag("gold_ores");
	private static final TagKey<Block> GRASS_BLOCKS = blockTag("grass_blocks");
	private static final TagKey<Block> NYLIUM = blockTag("nylium");
	private static final TagKey<Block> DIRT = blockTag("dirt");
	private static final TagKey<Block> SUBSTRATE = blockTag("substrate_overworld");
	private static final TagKey<Block> SAND = blockTag("sand");
	private static final TagKey<Block> STONE_OVERWORLD = blockTag("base_stone_overworld");
	private static final TagKey<Block> STONE_NETHER = blockTag("base_stone_nether");

	private WorldUtil() {
	}

	private static TagKey<Block> blockTag(String path) {
		return TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace(path));
	}

	private static TagKey<Item> itemTag(String path) {
		return TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace(path));
	}

	public static boolean isLog(BlockState state) {
		return state.is(LOGS);
	}

	public static boolean isLeaves(BlockState state) {
		return state.is(LEAVES);
	}

	public static boolean isOre(BlockState state) {
		return state.is(ConventionalBlockTags.ORES);
	}

	public static boolean isValuableOre(BlockState state) {
		return state.is(DIAMOND_ORES) || state.is(EMERALD_ORES) || state.is(GOLD_ORES) || state.is(Blocks.ANCIENT_DEBRIS);
	}

	public static boolean isBaseStone(BlockState state) {
		return state.is(STONE_OVERWORLD) || state.is(STONE_NETHER);
	}

	/** Ground the world may open up. Anything a player is likely to have built with is left out. */
	public static boolean isNaturalGround(BlockState state) {
		return isBaseStone(state) || state.is(DIRT) || state.is(SUBSTRATE) || state.is(SAND) || state.is(NYLIUM)
				|| state.is(Blocks.END_STONE);
	}

	public static boolean canGrasp(BlockState ground) {
		return ground.is(GRASS_BLOCKS) || ground.is(NYLIUM) || ground.is(LEAVES) || ground.is(Blocks.MOSS_BLOCK);
	}

	public static boolean isChest(BlockState state) {
		return state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.BARREL);
	}

	/** Two blocks of free, dry space on a solid floor. */
	public static boolean isStandable(ServerLevel level, BlockPos pos) {
		return level.hasChunkAt(pos) && isFree(level, pos) && isFree(level, pos.above())
				&& level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	private static boolean isFree(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
	}

	/** Tries a few random spots in a ring around {@code centre}. Returns null if none is suitable. */
	public static BlockPos findSpawn(ServerLevel level, BlockPos centre, int minRadius, int maxRadius) {
		RandomSource random = level.getRandom();

		for (int attempt = 0; attempt < 12; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double distance = minRadius + random.nextDouble() * (maxRadius - minRadius);
			BlockPos column = centre.offset(
					(int) Math.round(Math.cos(angle) * distance), 0, (int) Math.round(Math.sin(angle) * distance));

			for (int dy = 2; dy >= -3; dy--) {
				BlockPos pos = column.above(dy);
				if (isStandable(level, pos)) return pos;
			}
		}

		return null;
	}
}
