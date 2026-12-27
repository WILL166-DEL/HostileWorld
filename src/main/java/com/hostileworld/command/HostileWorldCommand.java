package com.hostileworld.command;

import java.util.Locale;
import java.util.stream.Collectors;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import com.hostileworld.config.HostileConfig;
import com.hostileworld.config.HostileConfig.Tone;
import com.hostileworld.progress.PlayerThreat;
import com.hostileworld.progress.ThreatData;
import com.hostileworld.sabotage.SabotageManager;
import com.hostileworld.sabotage.SabotageType;
import com.hostileworld.sabotage.Sabotages;

/** {@code /hostileworld ...}. Everyone may use status and base; the rest needs operator rights or cheats. */
public final class HostileWorldCommand {
	private HostileWorldCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		// Event names are literals, so the game completes them with Tab.
		LiteralArgumentBuilder<CommandSourceStack> trigger = admin("trigger");

		for (SabotageType type : SabotageType.values()) {
			trigger.then(Commands.literal(type.id()).executes(context -> trigger(context.getSource(), type)));
		}

		LiteralArgumentBuilder<CommandSourceStack> tone = admin("tone");

		for (Tone value : Tone.values()) {
			tone.then(Commands.literal(value.name().toLowerCase(Locale.ROOT)).executes(context -> {
				HostileConfig.get().tone = value;
				HostileConfig.save();
				return reply(context.getSource(), "Tone set to " + value.name().toLowerCase(Locale.ROOT) + ".");
			}));
		}

		dispatcher.register(Commands.literal("hostileworld")
				.then(Commands.literal("status").executes(context -> status(context.getSource())))
				.then(Commands.literal("base")
						.then(Commands.literal("set").executes(context -> setBase(context.getSource())))
						.then(Commands.literal("clear").executes(context -> clearBase(context.getSource()))))
				.then(trigger)
				.then(tone)
				.then(admin("threat")
						.then(Commands.literal("set")
								.then(Commands.argument("level", IntegerArgument.integer(0, 10)).executes(context ->
										setThreat(context.getSource(), IntegerArgument.getInteger(context, "level")))))
						.then(Commands.literal("auto").executes(context -> autoThreat(context.getSource())))
						.then(Commands.literal("reset").executes(context -> resetThreat(context.getSource()))))
				.then(admin("reload").executes(context -> reload(context.getSource()))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> admin(String name) {
		return Commands.literal(name).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
	}

	private static int trigger(CommandSourceStack source, SabotageType type) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();

		if (type.armHint() != null) {
			SabotageManager.arm(player, type);
			return reply(source, "Armed " + type.id() + ". To set it off: " + type.armHint());
		}

		boolean started = SabotageManager.force(player, type, () -> switch (type) {
			case PIT -> Sabotages.pit(player);
			case LAVA_SEAL -> Sabotages.lavaSeal(player);
			case MOB_ALERT -> Sabotages.mobAlert(player, player.blockPosition());
			default -> Sabotages.whisper(player);
		});
		if (started) return reply(source, "Triggered " + type.id() + ".");

		String reason = switch (type) {
			case PIT -> "Stand still on natural ground at least four blocks thick.";
			case LAVA_SEAL -> "Stand in an Overworld tunnel at Y 50 or lower, with 5 clear blocks behind you and no wood or chests nearby.";
			case MOB_ALERT -> "There must be a hostile mob within 24 blocks that has no target yet.";
			default -> "";
		};
		source.sendFailure(Component.literal("Could not start " + type.id() + " here. You may be inside a protected base. " + reason));
		return 0;
	}

	private static int status(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		ThreatData data = ThreatData.get(source.getServer());
		PlayerThreat threat = data.player(player.getUUID());
		String milestones = threat.milestones().stream().sorted()
				.map(milestone -> milestone.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", "));
		String base = threat.base() == null ? "none" : threat.base().pos().toShortString();

		return reply(source, "Threat " + data.threat(player.getUUID()) + "/" + HostileConfig.get().maxThreatLevel
				+ "\nMilestones: " + (milestones.isEmpty() ? "none" : milestones)
				+ "\nProtected base: " + base
				+ (data.isDragonDefeated() ? "\nThe dragon is dead." : ""));
	}

	private static int setBase(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		HostileConfig config = HostileConfig.get();

		if (!config.baseProtection) {
			source.sendFailure(Component.literal("Base protection is turned off in the config."));
			return 0;
		}

		if (player.level().dimension() != Level.OVERWORLD) {
			source.sendFailure(Component.literal("Your base must be in the Overworld."));
			return 0;
		}

		ThreatData data = ThreatData.get(source.getServer());
		PlayerThreat threat = data.player(player.getUUID());
		long now = source.getServer().overworld().getGameTime();
		// baseSetAt survives "base clear", so clearing first does not skip the wait.
		long wait = threat.baseSetAt() + config.baseMoveCooldownMinutes * 1200L - now;

		if (threat.baseSetAt() != 0 && wait > 0) {
			source.sendFailure(Component.literal("You can move your base in " + (wait / 1200 + 1) + " min."));
			return 0;
		}

		data.setBase(player.getUUID(), GlobalPos.of(player.level().dimension(), player.blockPosition()), now);
		return reply(source, "Base set. The world will leave everything within " + config.baseRadius + " blocks alone.");
	}

	private static int clearBase(CommandSourceStack source) throws CommandSyntaxException {
		ThreatData.get(source.getServer()).setBase(source.getPlayerOrException().getUUID(), null, 0);
		return reply(source, "Base protection removed.");
	}

	private static int setThreat(CommandSourceStack source, int level) throws CommandSyntaxException {
		ThreatData data = ThreatData.get(source.getServer());
		ServerPlayer player = source.getPlayerOrException();
		data.setOverride(player.getUUID(), level);
		return reply(source, "Threat fixed at " + data.threat(player.getUUID()) + ". Use /hostileworld threat auto to undo.");
	}

	private static int autoThreat(CommandSourceStack source) throws CommandSyntaxException {
		ThreatData.get(source.getServer()).clearOverride(source.getPlayerOrException().getUUID());
		return reply(source, "Threat follows your progress again.");
	}

	private static int resetThreat(CommandSourceStack source) throws CommandSyntaxException {
		ThreatData.get(source.getServer()).reset(source.getPlayerOrException().getUUID());
		return reply(source, "Progress forgotten. Items you still carry will be noticed again.");
	}

	private static int reload(CommandSourceStack source) {
		if (HostileConfig.load()) return reply(source, "Config reloaded.");
		source.sendFailure(Component.literal("The config file has an error. The old settings are still active; see the log."));
		return 0;
	}

	private static int reply(CommandSourceStack source, String message) {
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}
}
