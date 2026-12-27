package com.hostileworld.sabotage;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

import com.hostileworld.config.HostileConfig;
import com.hostileworld.progress.ProgressTracker;
import com.hostileworld.progress.ThreatData;

/**
 * The per-tick part of the mod. Each check runs on its own interval and is offset by the player's entity id, so a
 * full server spreads the work over many ticks instead of doing it all at once.
 */
public final class AmbientDirector {
	private static final int MOVEMENT_INTERVAL = 2;
	private static final int PORTAL_INTERVAL = 5;
	private static final int INVENTORY_INTERVAL = 40;
	private static final int STRUCTURE_INTERVAL = 100;
	private static final int GRASP_INTERVAL = 100;

	private AmbientDirector() {
	}

	public static void tick(MinecraftServer server) {
		if (!HostileConfig.get().enabled) return;
		int now = server.getTickCount();
		ThreatData data = ThreatData.get(server);

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || !player.isAlive()) continue;

			int turn = now + player.getId();
			PlayerSession session = SabotageManager.session(player);

			if (turn % INVENTORY_INTERVAL == 0) ProgressTracker.checkInventory(player, data);
			if (turn % STRUCTURE_INTERVAL == 0) ProgressTracker.checkStructure(player, data, session);
			if (turn % MOVEMENT_INTERVAL == 0) checkMovement(player, session, now);
			if (turn % PORTAL_INTERVAL == 0) checkPortal(player, session, now);
			if (now >= session.nextAmbientAt) ambient(player, session, data, now);
		}
	}

	private static void checkMovement(ServerPlayer player, PlayerSession session, int now) {
		if (player.onGround() || player.isInWater()) {
			session.fallHandled = false;
		} else if (!session.fallHandled && player.fallDistance > 2 && !player.isFallFlying()) {
			// One roll per fall, however long the fall is.
			session.fallHandled = true;
			Sabotages.waterFreeze(player);
		}

		if (player.isSprinting() && player.onGround() && now >= session.nextGraspCheckAt) {
			session.nextGraspCheckAt = now + GRASP_INTERVAL;
			Sabotages.grasp(player);
		}
	}

	private static void checkPortal(ServerPlayer player, PlayerSession session, int now) {
		BlockPos feet = player.blockPosition();
		boolean inPortal = player.level().getBlockState(feet).is(Blocks.NETHER_PORTAL);

		if (inPortal && !session.inPortal && now >= session.ignorePortalUntil) Sabotages.portalFlicker(player, feet);
		session.inPortal = inPortal;
	}

	private static void ambient(ServerPlayer player, PlayerSession session, ThreatData data, int now) {
		ServerLevel level = player.level();
		RandomSource random = level.getRandom();
		int threat = data.threat(player.getUUID());

		// At threat 10 the world acts about twice as often as at threat 0. The random part keeps it unpredictable.
		double seconds = HostileConfig.get().ambientIntervalSeconds * (1.0 - threat * 0.05) * (0.6 + random.nextDouble() * 0.8);
		session.nextAmbientAt = now + (int) (seconds * 20);

		boolean acted = switch (random.nextInt(4)) {
			case 0 -> Sabotages.pit(player);
			case 1 -> Sabotages.lavaSeal(player);
			case 2 -> Sabotages.mobAlert(player, player.blockPosition());
			default -> false;
		};
		if (!acted) Sabotages.whisper(player);
	}
}
