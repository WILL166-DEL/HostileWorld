package com.hostileworld.sabotage;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import com.hostileworld.config.HostileConfig;
import com.hostileworld.progress.ThreatData;
import com.hostileworld.util.WorldUtil;

/** Connects game events to sabotages. In singleplayer these also fire on the client, hence the ServerPlayer checks. */
public final class EventHooks {
	private static final int ARRIVAL_TICKS = 200;

	private EventHooks() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register(EventHooks::beforeBreak);
		PlayerBlockBreakEvents.AFTER.register(EventHooks::afterBreak);
		UseBlockCallback.EVENT.register(EventHooks::useBlock);
		UseItemCallback.EVENT.register(EventHooks::useItem);

		EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
			if (entity instanceof ServerPlayer player) Sabotages.bed(player, pos.immutable());
		});

		ServerPlayerEvents.JOIN.register(SabotageManager::startGrace);
		ServerPlayerEvents.LEAVE.register(SabotageManager::forget);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> SabotageManager.startGrace(newPlayer));

		// Arriving through a portal should not count as stepping into it.
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) ->
				SabotageManager.session(player).ignorePortalUntil =
						destination.getServer().getTickCount() + ARRIVAL_TICKS);

		// The dragon leaves the level when its death animation ends, whatever killed it.
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof EnderDragon dragon && dragon.getHealth() <= 0) dragonDefeated(level.getServer());
		});
	}

	private static boolean beforeBreak(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		return !(player instanceof ServerPlayer serverPlayer && WorldUtil.isOre(state)
				&& Sabotages.oreFlee(serverPlayer, pos.immutable(), state));
	}

	private static void afterBreak(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		if (!(player instanceof ServerPlayer serverPlayer)) return;
		BlockPos fixed = pos.immutable();

		if (WorldUtil.isLog(state)) {
			Sabotages.tree(serverPlayer, fixed);
		} else if (WorldUtil.isOre(state)) {
			boolean alerted = WorldUtil.isValuableOre(state) && Sabotages.mobAlert(serverPlayer, fixed);
			if (!alerted) Sabotages.oreDecoy(serverPlayer, fixed);
		}
	}

	private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer && hand == InteractionHand.MAIN_HAND
				&& !player.isShiftKeyDown() && !player.isSpectator()
				&& WorldUtil.isChest(level.getBlockState(hit.getBlockPos()))
				&& Sabotages.chest(serverPlayer, hit.getBlockPos())) {
			return InteractionResult.FAIL;
		}

		return InteractionResult.PASS;
	}

	private static InteractionResult useItem(Player player, Level level, InteractionHand hand) {
		if (!(player instanceof ServerPlayer serverPlayer) || !player.getItemInHand(hand).is(Items.ENDER_EYE)
				|| level.dimension() != Level.OVERWORLD || isAimingAtFrame(serverPlayer)) {
			return InteractionResult.PASS;
		}

		if (Sabotages.eyeMislead(serverPlayer, hand)) return InteractionResult.SUCCESS;
		Sabotages.eyeAmbush(serverPlayer);
		return InteractionResult.PASS;
	}

	/** Filling the End portal is never interfered with. */
	private static boolean isAimingAtFrame(ServerPlayer player) {
		Vec3 eye = new Vec3(player.getX(), player.getEyeY(), player.getZ());
		Vec3 reach = eye.add(player.getLookAngle().scale(6));
		BlockHitResult hit = player.level().clip(
				new ClipContext(eye, reach, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		return player.level().getBlockState(hit.getBlockPos()).is(Blocks.END_PORTAL_FRAME);
	}

	private static void dragonDefeated(MinecraftServer server) {
		ThreatData data = ThreatData.get(server);
		if (data.isDragonDefeated()) return;

		data.setDragonDefeated();
		if (HostileConfig.get().stopAfterDragonDeath) server.getPlayerList().getPlayers().forEach(Whispers::defeated);
	}
}
