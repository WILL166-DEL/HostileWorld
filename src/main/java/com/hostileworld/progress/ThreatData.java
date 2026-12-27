package com.hostileworld.progress;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import com.hostileworld.HostileWorld;
import com.hostileworld.config.HostileConfig;

/** Saved with the world, so every world remembers each player separately. */
public final class ThreatData extends SavedData {
	private static final Codec<ThreatData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, PlayerThreat.CODEC).fieldOf("players").forGetter(d -> d.players),
			Codec.BOOL.optionalFieldOf("dragon_defeated", false).forGetter(d -> d.dragonDefeated)
	).apply(instance, ThreatData::new));

	private static final SavedDataType<ThreatData> TYPE = new SavedDataType<>(
			HostileWorld.id("threat"), ThreatData::new, CODEC, null);

	private final Map<UUID, PlayerThreat> players;
	private boolean dragonDefeated;

	public ThreatData() {
		this(Map.of(), false);
	}

	private ThreatData(Map<UUID, PlayerThreat> players, boolean dragonDefeated) {
		this.players = new HashMap<>(players); // The codec hands over an immutable map.
		this.dragonDefeated = dragonDefeated;
	}

	public static ThreatData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public PlayerThreat player(UUID id) {
		return players.computeIfAbsent(id, key -> new PlayerThreat());
	}

	public int threat(UUID id) {
		return player(id).threat(HostileConfig.get().maxThreatLevel);
	}

	/** @return true if this is the first time the player reached it. */
	public boolean unlock(UUID id, Milestone milestone) {
		boolean added = player(id).milestones.add(milestone);
		if (added) setDirty();
		return added;
	}

	public void setOverride(UUID id, int threat) {
		player(id).override = threat;
		setDirty();
	}

	public void clearOverride(UUID id) {
		setOverride(id, PlayerThreat.NO_OVERRIDE);
	}

	public void reset(UUID id) {
		PlayerThreat player = player(id);
		player.milestones.clear();
		player.override = PlayerThreat.NO_OVERRIDE;
		dragonDefeated = false;
		setDirty();
	}

	public void setBase(UUID id, GlobalPos base, long gameTime) {
		PlayerThreat player = player(id);
		player.base = base;
		if (base != null) player.baseSetAt = gameTime;
		setDirty();
	}

	public boolean isDragonDefeated() {
		return dragonDefeated;
	}

	public void setDragonDefeated() {
		dragonDefeated = true;
		setDirty();
	}

	/** True inside anyone's base, so one player's bad luck cannot wreck another player's build. */
	public boolean isProtected(ServerLevel level, BlockPos pos) {
		HostileConfig config = HostileConfig.get();
		if (!config.baseProtection) return false;

		for (PlayerThreat player : players.values()) {
			GlobalPos base = player.base;

			if (base != null && base.dimension() == level.dimension()
					&& Math.abs(base.pos().getX() - pos.getX()) <= config.baseRadius
					&& Math.abs(base.pos().getZ() - pos.getZ()) <= config.baseRadius) {
				return true;
			}
		}

		return false;
	}
}
