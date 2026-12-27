package com.hostileworld;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import com.hostileworld.command.HostileWorldCommand;
import com.hostileworld.config.HostileConfig;
import com.hostileworld.sabotage.AmbientDirector;
import com.hostileworld.sabotage.EventHooks;
import com.hostileworld.sabotage.SabotageManager;
import com.hostileworld.util.TaskScheduler;
import com.hostileworld.util.TerrainRestorer;

/** Entry point. All logic is server-side, so vanilla clients can join a server running this mod. */
public final class HostileWorld implements ModInitializer {
	public static final String MOD_ID = "hostileworld";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		HostileConfig.load();
		EventHooks.register();

		CommandRegistrationCallback.EVENT.register(
				(dispatcher, buildContext, selection) -> HostileWorldCommand.register(dispatcher));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			TaskScheduler.tick(server);
			TerrainRestorer.tick(server);
			AmbientDirector.tick(server);
		});

		// Put every temporary change back before the world is saved for the last time.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			TaskScheduler.shutdown();
			TerrainRestorer.restoreAll(server);
		});
		// Singleplayer can open another world in the same process, so no state may leak between them.
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SabotageManager.clear());

		LOGGER.info("HostileWorld is awake (tone: {}).", HostileConfig.get().tone);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
