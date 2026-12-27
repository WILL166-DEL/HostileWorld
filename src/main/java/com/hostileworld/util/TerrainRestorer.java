package com.hostileworld.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/**
 * Makes temporary terrain changes and undoes them later. A block goes back only if the temporary block is still
 * there, so nothing the player builds in the meantime is overwritten.
 */
public final class TerrainRestorer {
	/** Skips neighbour updates, so half-removed portals do not collapse and sand does not fall. */
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int RETRY_TICKS = 40;

	private static final class Change {
		final ResourceKey<Level> dimension;
		final Map<BlockPos, BlockState> originals;
		final Block temporary;
		long dueTick;

		Change(ResourceKey<Level> dimension, Map<BlockPos, BlockState> originals, Block temporary, long dueTick) {
			this.dimension = dimension;
			this.originals = originals;
			this.temporary = temporary;
			this.dueTick = dueTick;
		}
	}

	private static final List<Change> CHANGES = new ArrayList<>();
	private static long now;

	private TerrainRestorer() {
	}

	/** Replaces every position with {@code temporary} and puts the originals back after {@code ticks}. */
	public static void replace(ServerLevel level, Iterable<BlockPos> positions, BlockState temporary, int ticks) {
		Map<BlockPos, BlockState> originals = new HashMap<>();

		for (BlockPos pos : positions) {
			BlockPos fixed = pos.immutable();
			originals.put(fixed, level.getBlockState(fixed));
		}

		// Fluids need the neighbour update or they would hang in the air.
		int flags = temporary.getFluidState().isEmpty() ? QUIET : Block.UPDATE_ALL;
		originals.keySet().forEach(pos -> level.setBlock(pos, temporary, flags));
		CHANGES.add(new Change(level.dimension(), originals, temporary.getBlock(), now + ticks));
	}

	public static void tick(MinecraftServer server) {
		now++;
		if (CHANGES.isEmpty()) return;

		Iterator<Change> iterator = CHANGES.iterator();

		while (iterator.hasNext()) {
			Change change = iterator.next();
			if (change.dueTick > now) continue;

			ServerLevel level = server.getLevel(change.dimension);

			if (level == null || restore(level, change, false)) {
				iterator.remove();
			} else {
				change.dueTick = now + RETRY_TICKS;
			}
		}
	}

	/** Called while the server stops. */
	public static void restoreAll(MinecraftServer server) {
		for (Change change : CHANGES) {
			ServerLevel level = server.getLevel(change.dimension);
			if (level != null) restore(level, change, true);
		}

		CHANGES.clear();
	}

	/** @return true once nothing is left to restore */
	private static boolean restore(ServerLevel level, Change change, boolean force) {
		if (!force) {
			for (BlockPos pos : change.originals.keySet()) {
				if (!level.hasChunkAt(pos)) return false; // Never load a chunk just for this.
				if (blocksEntity(level, pos, change.originals.get(pos))) return false;
			}
		}

		change.originals.forEach((pos, original) -> {
			if (!level.getBlockState(pos).is(change.temporary)) return;
			if (force && blocksEntity(level, pos, original)) return; // Do not bury anyone on shutdown.
			if (original.is(Blocks.NETHER_PORTAL) && !portalStillFits(level, pos, original, change.originals)) return;

			level.setBlock(pos, original, original.is(Blocks.NETHER_PORTAL) ? QUIET : Block.UPDATE_ALL);
		});
		return true;
	}

	private static boolean blocksEntity(ServerLevel level, BlockPos pos, BlockState original) {
		return !original.getCollisionShape(level, pos).isEmpty()
				&& !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty();
	}

	/** Each portal block must still touch obsidian or another block of the same portal on all four sides. */
	private static boolean portalStillFits(ServerLevel level, BlockPos pos, BlockState portal,
			Map<BlockPos, BlockState> group) {
		boolean alongX = portal.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X;
		BlockPos[] sides = {
				pos.above(), pos.below(),
				alongX ? pos.east() : pos.north(),
				alongX ? pos.west() : pos.south()
		};

		for (BlockPos side : sides) {
			if (!group.containsKey(side) && !level.getBlockState(side).is(Blocks.OBSIDIAN)) return false;
		}

		return true;
	}
}
