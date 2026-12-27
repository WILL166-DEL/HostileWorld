package com.hostileworld.progress;

import com.mojang.serialization.Codec;

/** Steps towards the dragon. The weights add up to 10, the highest threat level. */
public enum Milestone {
	WOOD(1),
	STONE(1),
	IRON(1),
	NETHER(1),
	BLAZE_ROD(1),
	ENDER_PEARL(1),
	EYE_OF_ENDER(1),
	STRONGHOLD(1),
	THE_END(2);

	public static final Codec<Milestone> CODEC = Codec.STRING.xmap(Milestone::valueOf, Milestone::name);

	private final int weight;

	Milestone(int weight) {
		this.weight = weight;
	}

	public int weight() {
		return weight;
	}
}
