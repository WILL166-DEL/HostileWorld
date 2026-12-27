package com.hostileworld.sabotage;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.GlobalPos;

/** Short-lived state for one online player. Never saved. Times are server ticks. */
public final class PlayerSession {
	final Map<SabotageType, Integer> readyAt = new EnumMap<>(SabotageType.class);
	final Map<GlobalPos, Integer> lockedChests = new HashMap<>();
	/** Set by {@code /hostileworld trigger}: the next matching opportunity always fires. */
	final Set<SabotageType> armed = EnumSet.noneOf(SabotageType.class);
	int nextSabotageAt;
	int nextAmbientAt;
	int nextGraspCheckAt;
	int ignorePortalUntil;
	boolean inPortal;
	boolean fallHandled;
	public boolean inStructure;
}
