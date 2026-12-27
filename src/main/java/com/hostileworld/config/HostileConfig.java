package com.hostileworld.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import com.hostileworld.HostileWorld;
import com.hostileworld.sabotage.SabotageType;

/** Loaded from {@code config/hostileworld.json}. Missing or out-of-range values are repaired on load. */
public final class HostileConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static HostileConfig instance = new HostileConfig();

	/** Changes the whispers and sounds. Mechanics are the same in both. */
	public enum Tone { HORROR, PLAYFUL }

	public static final class EventSettings {
		public boolean enabled = true;
		/** Chance per opportunity (0-1) before threat scaling. */
		public double chance;
		public int cooldownSeconds;
		public int minThreat;

		public EventSettings() {
		}

		public EventSettings(double chance, int cooldownSeconds, int minThreat) {
			this.chance = chance;
			this.cooldownSeconds = cooldownSeconds;
			this.minThreat = minThreat;
		}
	}

	public boolean enabled = true;
	public Tone tone = Tone.HORROR;

	// Fairness
	/** Threat never rises above this (0-10). */
	public int maxThreatLevel = 10;
	/** Warning time between the cue and the event. 20 ticks = 1 second. */
	public int telegraphTicks = 30;
	/** Minimum gap between any two sabotages aimed at the same player. */
	public int globalCooldownSeconds = 20;
	/** No sabotage for this long after joining or respawning. */
	public int graceSeconds = 60;
	/** No sabotage while the player's health is at or below this (20 = full). */
	public float mercyHealth = 6.0F;
	/** Sabotage stops for everyone once the dragon has died. */
	public boolean stopAfterDragonDeath = true;

	// Base protection
	public boolean baseProtection = true;
	public int baseRadius = 32;
	public int baseMoveCooldownMinutes = 20;

	// World damage
	/** False: TNT and bed blasts hurt entities only. */
	public boolean explosionsBreakBlocks = false;
	public float bedExplosionPower = 3.0F;
	public float tntExplosionPower = 2.5F;
	/** How long pits, lava, ice and dead portals last before the terrain is put back. */
	public int terrainRestoreSeconds = 12;
	public int chestLockSeconds = 10;

	// Pacing and performance
	public int ambientIntervalSeconds = 75;
	public int maxNearbyHostiles = 16;
	public int maxMobsAlerted = 6;
	/** No new sabotage starts while the average tick is slower than this. 50 ms is the limit for 20 TPS. */
	public double pauseAboveMspt = 42.0;

	public Map<String, EventSettings> events = new LinkedHashMap<>();

	public static HostileConfig get() {
		return instance;
	}

	public EventSettings event(SabotageType type) {
		return events.get(type.id());
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(HostileWorld.MOD_ID + ".json");
	}

	/** @return false if the file could not be read; the previous settings then stay active. */
	public static boolean load() {
		Path file = path();
		HostileConfig loaded = null;

		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				loaded = GSON.fromJson(reader, HostileConfig.class);
			} catch (IOException | JsonParseException e) {
				// Leave the broken file alone so a typo never wipes someone's settings.
				HostileWorld.LOGGER.error("Could not read {}. Keeping the current settings.", file, e);
				instance.repair();
				return false;
			}
		}

		instance = loaded == null ? new HostileConfig() : loaded;
		instance.repair();
		save();
		return true;
	}

	public static void save() {
		Path file = path();
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");

		try {
			Files.createDirectories(file.getParent());

			try (Writer writer = Files.newBufferedWriter(temp)) {
				GSON.toJson(instance, writer);
			}

			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			HostileWorld.LOGGER.error("Could not save {}", file, e);
		}
	}

	private void repair() {
		if (tone == null) tone = Tone.HORROR;
		if (events == null) events = new LinkedHashMap<>();

		maxThreatLevel = clamp(maxThreatLevel, 0, 10);
		telegraphTicks = clamp(telegraphTicks, 10, 200);
		globalCooldownSeconds = clamp(globalCooldownSeconds, 0, 3600);
		graceSeconds = clamp(graceSeconds, 0, 3600);
		mercyHealth = Math.clamp(mercyHealth, 0.0F, 20.0F);
		baseRadius = clamp(baseRadius, 4, 256);
		baseMoveCooldownMinutes = clamp(baseMoveCooldownMinutes, 0, 1440);
		bedExplosionPower = Math.clamp(bedExplosionPower, 0.0F, 6.0F);
		tntExplosionPower = Math.clamp(tntExplosionPower, 0.0F, 6.0F);
		terrainRestoreSeconds = clamp(terrainRestoreSeconds, 3, 600);
		chestLockSeconds = clamp(chestLockSeconds, 1, 300);
		ambientIntervalSeconds = clamp(ambientIntervalSeconds, 10, 3600);
		maxNearbyHostiles = clamp(maxNearbyHostiles, 0, 64);
		maxMobsAlerted = clamp(maxMobsAlerted, 0, 32);
		pauseAboveMspt = Math.clamp(pauseAboveMspt, 5.0, 1000.0);

		for (SabotageType type : SabotageType.values()) {
			EventSettings settings = events.get(type.id());

			if (settings == null) {
				events.put(type.id(), type.defaults());
			} else {
				settings.chance = Math.clamp(settings.chance, 0.0, 1.0);
				settings.cooldownSeconds = clamp(settings.cooldownSeconds, 0, 86400);
				settings.minThreat = clamp(settings.minThreat, 0, 10);
			}
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
