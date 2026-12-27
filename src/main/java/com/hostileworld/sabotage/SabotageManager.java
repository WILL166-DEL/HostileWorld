package com.hostileworld.sabotage;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import com.hostileworld.config.HostileConfig;
import com.hostileworld.config.HostileConfig.EventSettings;
import com.hostileworld.progress.ThreatData;
import com.hostileworld.util.TaskScheduler;

/** Decides whether a sabotage may happen, and gives the player a warning before it does. */
public final class SabotageManager {
	private static final int PULSE_TICKS = 6;
	private static final Map<UUID, PlayerSession> SESSIONS = new HashMap<>();

	private SabotageManager() {
	}

	public static PlayerSession session(ServerPlayer player) {
		return SESSIONS.computeIfAbsent(player.getUUID(), id -> new PlayerSession());
	}

	public static void forget(ServerPlayer player) {
		SESSIONS.remove(player.getUUID());
	}

	public static void clear() {
		SESSIONS.clear();
	}

	public static void startGrace(ServerPlayer player) {
		int now = player.level().getServer().getTickCount();
		PlayerSession session = session(player);
		session.nextSabotageAt = now + HostileConfig.get().graceSeconds * 20;
		session.nextAmbientAt = session.nextSabotageAt;
	}

	/**
	 * Runs {@code sabotage} if every rule allows it. Cooldowns start only when it returns true, so a sabotage that
	 * finds no suitable place costs nothing.
	 */
	public static boolean attempt(ServerPlayer player, SabotageType type, BlockPos pos, BooleanSupplier sabotage) {
		PlayerSession session = session(player);
		boolean forced = session.armed.contains(type);

		if (!forced && !passesRules(player, type, session)) return false;
		if (ThreatData.get(player.level().getServer()).isProtected(player.level(), pos)) return false;
		if (!sabotage.getAsBoolean()) return false;

		HostileConfig config = HostileConfig.get();
		int now = player.level().getServer().getTickCount();
		session.armed.remove(type);
		session.readyAt.put(type, now + config.event(type).cooldownSeconds * 20);
		session.nextSabotageAt = now + config.globalCooldownSeconds * 20;
		return true;
	}

	/** Makes the next matching opportunity fire. Skips chance, cooldown and threat, but never a protected base. */
	public static void arm(ServerPlayer player, SabotageType type) {
		session(player).armed.add(type);
	}

	/** Fires a sabotage now, ignoring chance, cooldown and threat. Does nothing inside a protected base. */
	public static boolean force(ServerPlayer player, SabotageType type, BooleanSupplier sabotage) {
		PlayerSession session = session(player);
		session.armed.add(type);

		try {
			return sabotage.getAsBoolean(); // The sabotage calls attempt() itself.
		} finally {
			session.armed.remove(type);
		}
	}

	private static boolean passesRules(ServerPlayer player, SabotageType type, PlayerSession session) {
		HostileConfig config = HostileConfig.get();
		EventSettings settings = config.event(type);
		MinecraftServer server = player.level().getServer();

		// Cheapest checks first: most calls end here.
		if (!config.enabled || !settings.enabled) return false;
		int now = server.getTickCount();
		if (now < session.nextSabotageAt || now < session.readyAt.getOrDefault(type, 0)) return false;
		if (player.isCreative() || player.isSpectator() || player.getHealth() <= config.mercyHealth) return false;

		ThreatData data = ThreatData.get(server);
		if (config.stopAfterDragonDeath && data.isDragonDefeated()) return false;
		int threat = data.threat(player.getUUID());
		if (threat < settings.minThreat || threat == 0) return false;
		if (isLagging(server)) return false;

		// From just over half the configured chance at low threat up to 1.5 times at threat 10.
		double chance = settings.chance * (0.5 + threat / 10.0);
		return player.level().getRandom().nextDouble() < chance;
	}

	static boolean isLagging(MinecraftServer server) {
		return server.getAverageTickTimeNanos() / 1_000_000.0 > HostileConfig.get().pauseAboveMspt;
	}

	/** Whisper, sound and particles at {@code pos}, then {@code action} once the warning time is over. */
	static void warnThen(ServerPlayer player, SabotageType type, BlockPos pos, Consumer<ServerPlayer> action) {
		warnThen(player, type, pos, HostileConfig.get().telegraphTicks, action);
	}

	static void warnThen(ServerPlayer player, SabotageType type, BlockPos pos, int delay, Consumer<ServerPlayer> action) {
		ServerLevel level = player.level();
		MinecraftServer server = level.getServer();
		UUID id = player.getUUID();

		Whispers.warn(player, type, pos);

		for (int tick = 0; tick < delay; tick += PULSE_TICKS) {
			TaskScheduler.in(tick, () -> pulse(level, pos));
		}

		TaskScheduler.in(delay, () -> {
			// Look the player up again: dying or changing dimension replaces or moves them.
			ServerPlayer current = server.getPlayerList().getPlayer(id);

			if (current != null && current.isAlive() && current.level() == level && level.hasChunkAt(pos)) {
				action.accept(current);
			}
		});
	}

	private static void pulse(ServerLevel level, BlockPos pos) {
		level.sendParticles(ParticleTypes.SCULK_SOUL,
				pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 4, 0.4, 0.3, 0.4, 0.02);
		level.sendParticles(ParticleTypes.SMOKE,
				pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.5, 0.3, 0.5, 0.01);
	}
}
