package com.hostileworld.progress;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.GlobalPos;

/** One player's saved progress. Change it only through {@link ThreatData}, which marks the file dirty. */
public final class PlayerThreat {
	static final int NO_OVERRIDE = -1;

	static final Codec<PlayerThreat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Milestone.CODEC.listOf().fieldOf("milestones").forGetter(p -> List.copyOf(p.milestones)),
			Codec.INT.optionalFieldOf("threat_override", NO_OVERRIDE).forGetter(p -> p.override),
			GlobalPos.CODEC.optionalFieldOf("base").forGetter(p -> Optional.ofNullable(p.base)),
			Codec.LONG.optionalFieldOf("base_set_at", 0L).forGetter(p -> p.baseSetAt)
	).apply(instance, PlayerThreat::new));

	final Set<Milestone> milestones = EnumSet.noneOf(Milestone.class);
	int override = NO_OVERRIDE;
	GlobalPos base;
	long baseSetAt;

	PlayerThreat() {
	}

	private PlayerThreat(List<Milestone> milestones, int override, Optional<GlobalPos> base, long baseSetAt) {
		this.milestones.addAll(milestones);
		this.override = override;
		this.base = base.orElse(null);
		this.baseSetAt = baseSetAt;
	}

	public boolean has(Milestone milestone) {
		return milestones.contains(milestone);
	}

	public boolean isComplete() {
		return milestones.size() == Milestone.values().length;
	}

	public int threat(int cap) {
		int total = override;

		if (override == NO_OVERRIDE) {
			total = 0;
			for (Milestone milestone : milestones) total += milestone.weight();
		}

		return Math.min(total, cap);
	}

	/** May be null. */
	public GlobalPos base() {
		return base;
	}

	public long baseSetAt() {
		return baseSetAt;
	}

	public Set<Milestone> milestones() {
		return Set.copyOf(milestones);
	}
}
