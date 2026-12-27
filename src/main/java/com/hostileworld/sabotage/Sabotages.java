package com.hostileworld.sabotage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.hostileworld.config.HostileConfig;
import com.hostileworld.util.TaskScheduler;
import com.hostileworld.util.TerrainRestorer;
import com.hostileworld.util.WorldUtil;

/** The sabotages themselves. Each public method returns true if its sabotage started. */
public final class Sabotages {
	private static final int MAX_PORTAL_BLOCKS = 128;

	private Sabotages() {
	}

	private static int restoreTicks() {
		return HostileConfig.get().terrainRestoreSeconds * 20;
	}

	// ---------------------------------------------------------------- mining

	/** The ore swaps places with nearby stone. A particle trail shows where it went, so nothing is lost. */
	public static boolean oreFlee(ServerPlayer player, BlockPos pos, BlockState ore) {
		return SabotageManager.attempt(player, SabotageType.ORE_FLEE, pos, () -> {
			ServerLevel level = player.level();
			RandomSource random = level.getRandom();

			for (int attempt = 0; attempt < 16; attempt++) {
				BlockPos target = pos.offset(random.nextInt(7) - 3, random.nextInt(5) - 2, random.nextInt(7) - 3);
				if (target.closerThan(pos, 2) || !level.hasChunkAt(target)) continue;

				BlockState stone = level.getBlockState(target);
				if (!WorldUtil.isBaseStone(stone)) continue;

				level.setBlock(target, ore, Block.UPDATE_ALL);
				level.setBlock(pos, stone, Block.UPDATE_ALL);
				trail(level, pos, target);
				Whispers.warn(player, SabotageType.ORE_FLEE, pos);
				return true;
			}

			return false;
		});
	}

	private static void trail(ServerLevel level, BlockPos from, BlockPos to) {
		Vec3 start = Vec3.atCenterOf(from);
		Vec3 step = Vec3.atCenterOf(to).subtract(start).scale(1 / 12.0);

		for (int i = 0; i <= 12; i++) {
			Vec3 point = start.add(step.scale(i));
			level.sendParticles(ParticleTypes.CLOUD, point.x, point.y, point.z, 2, 0.05, 0.05, 0.05, 0.0);
		}
	}

	/** The player keeps the ore, but silverfish follow it out. */
	public static boolean oreDecoy(ServerPlayer player, BlockPos pos) {
		if (!canSpawn(player)) return false;

		return SabotageManager.attempt(player, SabotageType.ORE_DECOY, pos, () -> {
			SabotageManager.warnThen(player, SabotageType.ORE_DECOY, pos, current -> {
				int count = 1 + current.level().getRandom().nextInt(2);
				for (int i = 0; i < count; i++) spawn(current, EntityTypes.SILVERFISH, pos);
			});
			return true;
		});
	}

	// ---------------------------------------------------------------- trees

	/** Called after a log is broken. The tree only counts as natural if leaves touch the top of its trunk. */
	public static boolean tree(ServerPlayer player, BlockPos broken) {
		ServerLevel level = player.level();
		List<BlockPos> trunk = new ArrayList<>();
		BlockPos cursor = broken.above();

		while (trunk.size() < 16 && WorldUtil.isLog(level.getBlockState(cursor))) {
			trunk.add(cursor);
			cursor = cursor.above();
		}

		if (trunk.size() < 2 || !touchesLeaves(level, trunk.getLast())) return false;
		return treeTnt(player, trunk) || treeFall(player, trunk);
	}

	private static boolean touchesLeaves(ServerLevel level, BlockPos pos) {
		for (Direction direction : Direction.values()) {
			if (WorldUtil.isLeaves(level.getBlockState(pos.relative(direction)))) return true;
		}

		return false;
	}

	private static boolean treeFall(ServerPlayer player, List<BlockPos> trunk) {
		BlockPos lowest = trunk.getFirst();

		return SabotageManager.attempt(player, SabotageType.TREE_FALL, lowest, () -> {
			SabotageManager.warnThen(player, SabotageType.TREE_FALL, lowest, current -> {
				ServerLevel level = current.level();

				for (BlockPos pos : trunk.subList(1, Math.min(5, trunk.size()))) {
					BlockState state = level.getBlockState(pos);
					if (!WorldUtil.isLog(state)) continue; // Already chopped.

					FallingBlockEntity log = FallingBlockEntity.fall(level, pos, state);
					Vec3 toPlayer = current.position().subtract(Vec3.atCenterOf(pos));
					Vec3 push = new Vec3(toPlayer.x, 0, toPlayer.z).normalize().scale(0.18);
					log.setDeltaMovement(push.x, 0.1, push.z);
					log.setHurtsEntities(1.0F, 4);
				}
			});
			return true;
		});
	}

	private static boolean treeTnt(ServerPlayer player, List<BlockPos> trunk) {
		BlockPos crown = trunk.getLast();

		return SabotageManager.attempt(player, SabotageType.TREE_TNT, crown, () -> {
			SabotageManager.warnThen(player, SabotageType.TREE_TNT, crown, current -> {
				ServerLevel level = current.level();
				PrimedTnt tnt = new PrimedTnt(level, current.getX(), crown.getY(), current.getZ(), null);
				tnt.setFuse(80);
				level.addFreshEntity(tnt);
				// Swap vanilla's blast for ours just before the fuse ends, so blocks are safe by default.
				TaskScheduler.in(70, () -> {
					if (tnt.isRemoved()) return;
					Vec3 at = tnt.position();
					tnt.discard();
					blast(level, at, HostileConfig.get().tntExplosionPower);
				}, tnt::discard);
			});
			return true;
		});
	}

	private static void blast(ServerLevel level, Vec3 at, float power) {
		Level.ExplosionInteraction interaction = HostileConfig.get().explosionsBreakBlocks
				? Level.ExplosionInteraction.TNT
				: Level.ExplosionInteraction.NONE;
		level.explode(null, at.x, at.y + 0.5, at.z, power, false, interaction);
	}

	// ---------------------------------------------------------------- terrain

	/** A 3x3 pit, three blocks deep: deep enough to trap, too shallow to hurt. Walking away avoids it. */
	public static boolean pit(ServerPlayer player) {
		if (!player.onGround()) return false;
		BlockPos centre = player.blockPosition().below();

		return SabotageManager.attempt(player, SabotageType.PIT, centre, () -> {
			if (pitBlocks(player.level(), centre).isEmpty()) return false;

			SabotageManager.warnThen(player, SabotageType.PIT, centre, current -> {
				List<BlockPos> blocks = pitBlocks(current.level(), centre); // The ground may have changed.
				if (!blocks.isEmpty()) {
					TerrainRestorer.replace(current.level(), blocks, Blocks.AIR.defaultBlockState(), restoreTicks());
				}
			});
			return true;
		});
	}

	/** Empty unless the whole pit is natural ground on a solid natural floor. */
	private static List<BlockPos> pitBlocks(ServerLevel level, BlockPos centre) {
		List<BlockPos> blocks = new ArrayList<>(27);

		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				for (int depth = 0; depth <= 3; depth++) {
					BlockPos pos = centre.offset(x, -depth, z);
					if (!level.hasChunkAt(pos) || !WorldUtil.isNaturalGround(level.getBlockState(pos))) return List.of();
					if (touchesFluid(level, pos)) return List.of(); // Never let lava or water pour in.
					if (depth < 3) blocks.add(pos);
				}
			}
		}

		return blocks;
	}

	private static boolean touchesFluid(ServerLevel level, BlockPos pos) {
		for (Direction direction : Direction.values()) {
			BlockPos side = pos.relative(direction);
			if (!level.hasChunkAt(side) || !level.getBlockState(side).getFluidState().isEmpty()) return true;
		}

		return false;
	}

	/** Lava fills the tunnel behind a miner for a few seconds. */
	public static boolean lavaSeal(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos feet = player.blockPosition();
		if (level.dimension() != Level.OVERWORLD || feet.getY() > 50 || level.canSeeSky(feet)) return false;

		Direction behind = player.getDirection().getOpposite();
		BlockPos pocket = null;

		for (int distance = 5; distance <= 7 && pocket == null; distance++) {
			BlockPos candidate = feet.relative(behind, distance);
			if (isLavaSafe(level, candidate)) pocket = candidate;
		}

		if (pocket == null) return false;
		BlockPos chosen = pocket;

		return SabotageManager.attempt(player, SabotageType.LAVA_SEAL, chosen, () -> {
			SabotageManager.warnThen(player, SabotageType.LAVA_SEAL, chosen, current -> {
				// Cancelled if the player ran towards it: the lava must never land on anyone.
				boolean tooClose = current.level().players().stream()
						.anyMatch(other -> other.blockPosition().closerThan(chosen, 4));

				if (!tooClose && isLavaSafe(current.level(), chosen)) {
					TerrainRestorer.replace(current.level(), List.of(chosen), Blocks.LAVA.defaultBlockState(), restoreTicks());
				}
			});
			return true;
		});
	}

	/** Standable, with nothing flammable and no containers close enough to be harmed. */
	private static boolean isLavaSafe(ServerLevel level, BlockPos pos) {
		if (!WorldUtil.isStandable(level, pos) || !level.getBlockState(pos).isAir()) return false;

		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 3, 4))) {
			if (!level.hasChunkAt(near)) return false;
			BlockState state = level.getBlockState(near);
			if (state.ignitedByLava() || state.hasBlockEntity()) return false;
		}

		return true;
	}

	/** Ice forms under a falling player, but only when the landing would leave them well above the mercy limit. */
	public static boolean waterFreeze(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos.MutableBlockPos cursor = player.blockPosition().mutable();
		int drop = 0;

		while (drop < 8 && level.hasChunkAt(cursor) && level.getBlockState(cursor).isAir()) {
			cursor.move(Direction.DOWN);
			drop++;
		}

		if (drop < 2 || !level.getBlockState(cursor).is(Blocks.WATER)) return false;

		double fallDamage = Math.max(0, player.fallDistance + drop - 3);
		if (player.getHealth() - fallDamage <= HostileConfig.get().mercyHealth + 2) return false;

		BlockPos surface = cursor.immutable();
		return SabotageManager.attempt(player, SabotageType.WATER_FREEZE, surface, () -> {
			List<BlockPos> water = new ArrayList<>(25);

			for (BlockPos pos : BlockPos.betweenClosed(surface.offset(-2, 0, -2), surface.offset(2, 0, 2))) {
				BlockState state = level.getBlockState(pos);
				if (state.is(Blocks.WATER) && state.getFluidState().isSource()) water.add(pos.immutable());
			}

			if (water.isEmpty()) return false;
			Whispers.warn(player, SabotageType.WATER_FREEZE, surface);
			TerrainRestorer.replace(level, water, Blocks.FROSTED_ICE.defaultBlockState(), restoreTicks());
			return true;
		});
	}

	/** Slows a fleeing player for three seconds. Jumping onto bare ground before the warning ends avoids it. */
	public static boolean grasp(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos feet = player.blockPosition();
		if (!WorldUtil.canGrasp(level.getBlockState(feet.below()))) return false;

		boolean chased = !level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16),
				mob -> mob.getTarget() == player).isEmpty();
		if (!chased) return false;

		return SabotageManager.attempt(player, SabotageType.GRASP, feet, () -> {
			SabotageManager.warnThen(player, SabotageType.GRASP, feet, 15, current -> {
				if (WorldUtil.canGrasp(current.level().getBlockState(current.blockPosition().below()))) {
					current.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
				}
			});
			return true;
		});
	}

	// ---------------------------------------------------------------- beds, portals, eyes, chests

	/** Runs once the player is already lying down, so the respawn point has always been set first. */
	public static void bed(ServerPlayer player, BlockPos bed) {
		boolean explode = SabotageManager.attempt(player, SabotageType.BED_EXPLODE, bed, () -> {
			// Wake the player at once: the rest of the warning time is for running.
			TaskScheduler.in(10, () -> wake(player));
			int delay = Math.max(50, HostileConfig.get().telegraphTicks + 20);
			SabotageManager.warnThen(player, SabotageType.BED_EXPLODE, bed, delay,
					current -> blast(current.level(), Vec3.atCenterOf(bed), HostileConfig.get().bedExplosionPower));
			return true;
		});
		if (explode) return;

		SabotageManager.attempt(player, SabotageType.BED_WAKE, bed, () -> {
			SabotageManager.warnThen(player, SabotageType.BED_WAKE, bed, Sabotages::wake);
			return true;
		});
	}

	private static void wake(ServerPlayer player) {
		if (player.isSleeping()) player.stopSleepInBed(true, true);
	}

	/** The portal goes dark, then relights by itself, so nobody is stranded in the Nether. */
	public static boolean portalFlicker(ServerPlayer player, BlockPos portal) {
		return SabotageManager.attempt(player, SabotageType.PORTAL_FLICKER, portal, () -> {
			SabotageManager.warnThen(player, SabotageType.PORTAL_FLICKER, portal, current -> {
				Set<BlockPos> blocks = connectedPortal(current.level(), portal);

				if (!blocks.isEmpty()) {
					TerrainRestorer.replace(current.level(), blocks, Blocks.AIR.defaultBlockState(), restoreTicks());
					Whispers.sound(current.level(), portal, "block.fire.extinguish");
				}
			});
			return true;
		});
	}

	/** Empty if the portal is gone or bigger than the block budget. */
	private static Set<BlockPos> connectedPortal(ServerLevel level, BlockPos start) {
		Set<BlockPos> found = new HashSet<>();
		Deque<BlockPos> open = new ArrayDeque<>();
		open.add(start);

		while (!open.isEmpty()) {
			BlockPos pos = open.poll();
			if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(Blocks.NETHER_PORTAL) || !found.add(pos)) continue;
			if (found.size() > MAX_PORTAL_BLOCKS) return Set.of();
			for (Direction direction : Direction.values()) open.add(pos.relative(direction));
		}

		return found;
	}

	/** Throws a real eye in a false direction. The whisper gives the lie away. */
	public static boolean eyeMislead(ServerPlayer player, InteractionHand hand) {
		return SabotageManager.attempt(player, SabotageType.EYE_MISLEAD, player.blockPosition(), () -> {
			ServerLevel level = player.level();
			ItemStack stack = player.getItemInHand(hand);
			double angle = level.getRandom().nextDouble() * Math.PI * 2;
			Vec3 lie = player.position().add(Math.cos(angle) * 1000, 0, Math.sin(angle) * 1000);

			EyeOfEnder eye = new EyeOfEnder(level, player.getX(), player.getY(0.5), player.getZ());
			eye.setItem(stack);
			eye.signalTo(lie);
			level.addFreshEntity(eye);
			stack.consume(1, player);

			Whispers.warn(player, SabotageType.EYE_MISLEAD, player.blockPosition());
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
					player.getX(), player.getEyeY() + 0.5, player.getZ(), 5, 0.4, 0.2, 0.4, 0.0);
			return true;
		});
	}

	public static boolean eyeAmbush(ServerPlayer player) {
		if (!canSpawn(player)) return false;
		BlockPos centre = player.blockPosition();

		return SabotageManager.attempt(player, SabotageType.EYE_AMBUSH, centre, () -> {
			SabotageManager.warnThen(player, SabotageType.EYE_AMBUSH, centre, Sabotages::ambush);
			return true;
		});
	}

	private static void ambush(ServerPlayer player) {
		ServerLevel level = player.level();
		List<EntityType<? extends Mob>> pool;

		if (level.dimension() == Level.NETHER) pool = List.of(EntityTypes.MAGMA_CUBE, EntityTypes.SKELETON);
		else if (level.dimension() == Level.END) pool = List.of(EntityTypes.ENDERMITE);
		else pool = List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.SPIDER);

		int count = 2 + level.getRandom().nextInt(2);

		for (int i = 0; i < count; i++) {
			BlockPos pos = WorldUtil.findSpawn(level, player.blockPosition(), 6, 10);
			if (pos != null) spawn(player, pool.get(level.getRandom().nextInt(pool.size())), pos);
		}
	}

	/** @return true if the chest should stay closed this time */
	public static boolean chest(ServerPlayer player, BlockPos pos) {
		PlayerSession session = SabotageManager.session(player);
		GlobalPos key = GlobalPos.of(player.level().dimension(), pos.immutable());
		int now = player.level().getServer().getTickCount();
		session.lockedChests.values().removeIf(until -> until <= now);

		if (session.lockedChests.containsKey(key)) {
			Whispers.warn(player, SabotageType.CHEST_LOCK, pos);
			return true;
		}

		return chestMimic(player, pos) || SabotageManager.attempt(player, SabotageType.CHEST_LOCK, pos, () -> {
			session.lockedChests.put(key, now + HostileConfig.get().chestLockSeconds * 20);
			Whispers.warn(player, SabotageType.CHEST_LOCK, pos);
			return true;
		});
	}

	/** The real chest and its contents are never touched. */
	private static boolean chestMimic(ServerPlayer player, BlockPos pos) {
		if (!canSpawn(player)) return false;

		return SabotageManager.attempt(player, SabotageType.CHEST_MIMIC, pos, () -> {
			BlockPos spot = WorldUtil.findSpawn(player.level(), pos, 1, 2);
			if (spot == null) return false;

			SabotageManager.warnThen(player, SabotageType.CHEST_MIMIC, pos, current -> {
				if (spawn(current, EntityTypes.ZOMBIE, spot) instanceof Zombie mimic) {
					mimic.setBaby(true);
					mimic.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHEST));
					mimic.setDropChance(EquipmentSlot.HEAD, 0.0F);
					mimic.setCustomName(Component.literal("Mimic"));
				}
			});
			return true;
		});
	}

	// ---------------------------------------------------------------- mobs

	/** Points existing hostile mobs at the player. Spawns nothing. */
	public static boolean mobAlert(ServerPlayer player, BlockPos pos) {
		return SabotageManager.attempt(player, SabotageType.MOB_ALERT, pos, () -> {
			if (listeners(player).isEmpty()) return false;

			SabotageManager.warnThen(player, SabotageType.MOB_ALERT, pos, current -> {
				List<Mob> mobs = listeners(current);
				int allowed = HostileConfig.get().maxMobsAlerted;
				// In the End these are endermen, and a whole pack of them is not survivable.
				if (current.level().dimension() == Level.END) allowed = Math.min(allowed, 2);
				int limit = Math.min(mobs.size(), allowed);
				for (Mob mob : mobs.subList(0, limit)) mob.setTarget(current);
			});
			return true;
		});
	}

	private static List<Mob> listeners(ServerPlayer player) {
		return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(24, 8, 24),
				mob -> mob instanceof Enemy && mob.isAlive() && mob.getTarget() == null);
	}

	public static boolean whisper(ServerPlayer player) {
		return SabotageManager.attempt(player, SabotageType.WHISPER, player.blockPosition(), () -> {
			Whispers.warn(player, SabotageType.WHISPER, player.blockPosition());
			return true;
		});
	}

	private static boolean canSpawn(ServerPlayer player) {
		ServerLevel level = player.level();
		return level.getDifficulty() != Difficulty.PEACEFUL;
	}

	/** Returns null if the area is already crowded or the game refused the spawn. */
	private static Mob spawn(ServerPlayer target, EntityType<? extends Mob> type, BlockPos pos) {
		ServerLevel level = target.level();
		int nearby = level.getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(32), mob -> mob instanceof Enemy).size();
		if (nearby >= HostileConfig.get().maxNearbyHostiles) return null;

		Mob mob = type.spawn(level, pos, EntitySpawnReason.TRIGGERED);

		if (mob != null) {
			mob.setTarget(target);
			level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
		}

		return mob;
	}
}
