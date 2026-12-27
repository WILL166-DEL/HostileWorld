package com.hostileworld.sabotage;

import com.hostileworld.config.HostileConfig.EventSettings;

/** Every way the world fights back, with its default balance. */
public enum SabotageType {
	ORE_FLEE("ore_flee", 0.10, 60, 1, "Mine any ore."),
	ORE_DECOY("ore_decoy", 0.10, 90, 2, "Mine any ore."),
	TREE_FALL("tree_fall", 0.12, 90, 1, "Break the lower trunk of a natural tree."),
	TREE_TNT("tree_tnt", 0.05, 240, 3, "Break the lower trunk of a natural tree."),
	PIT("pit", 0.50, 180, 2, null),
	LAVA_SEAL("lava_seal", 0.40, 300, 4, null),
	WATER_FREEZE("water_freeze", 0.25, 120, 3, "Fall or jump more than 2 blocks towards water."),
	GRASP("grasp", 0.25, 60, 2, "Sprint over grass while a mob is chasing you."),
	BED_WAKE("bed_wake", 0.25, 300, 3, "Sleep in a bed."),
	BED_EXPLODE("bed_explode", 0.08, 1200, 7, "Sleep in a bed."),
	PORTAL_FLICKER("portal_flicker", 0.30, 300, 4, "Step into a Nether portal."),
	EYE_MISLEAD("eye_mislead", 0.25, 120, 7, "Throw an Eye of Ender in the Overworld."),
	EYE_AMBUSH("eye_ambush", 0.25, 180, 7, "Throw an Eye of Ender in the Overworld."),
	CHEST_LOCK("chest_lock", 0.10, 120, 3, "Open a chest or barrel without sneaking."),
	CHEST_MIMIC("chest_mimic", 0.06, 300, 4, "Open a chest or barrel without sneaking."),
	MOB_ALERT("mob_alert", 0.35, 90, 3, null),
	WHISPER("whisper", 1.0, 60, 1, null);

	private final String id;
	private final double chance;
	private final int cooldownSeconds;
	private final int minThreat;
	private final String armHint;

	SabotageType(String id, double chance, int cooldownSeconds, int minThreat, String armHint) {
		this.id = id;
		this.chance = chance;
		this.cooldownSeconds = cooldownSeconds;
		this.minThreat = minThreat;
		this.armHint = armHint;
	}

	public String id() {
		return id;
	}

	public EventSettings defaults() {
		return new EventSettings(chance, cooldownSeconds, minThreat);
	}

	/** What the player must do for a debug trigger to fire, or null if it can fire straight away. */
	public String armHint() {
		return armHint;
	}
}
