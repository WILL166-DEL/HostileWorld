package com.hostileworld.test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import com.hostileworld.HostileWorld;
import com.hostileworld.progress.ThreatData;
import com.hostileworld.sabotage.SabotageManager;
import com.hostileworld.sabotage.SabotageType;
import com.hostileworld.sabotage.Sabotages;

public class HostileWorldGameTest {
	private final List<String> failures = new ArrayList<>();
	private GameTestHelper helper;
	private ServerLevel level;
	private MinecraftServer server;
	private ServerPlayer player;
	private BlockPos o;
	private int clock = 1;

	private void at(int delay, String name, Runnable action) {
		clock += delay;
		helper.runAfterDelay(clock, () -> {
			try {
				action.run();
			} catch (RuntimeException | AssertionError e) {
				failures.add(name);
				HostileWorld.LOGGER.error("HWTEST FAIL {}", name, e);
			}
		});
	}

	private void check(int delay, String name, BooleanSupplier test) {
		at(delay, name, () -> {
			boolean ok = test.getAsBoolean();
			if (!ok) failures.add(name);
			HostileWorld.LOGGER.info("HWTEST {} {}", ok ? "PASS" : "FAIL", name);
		});
	}

	private void cmd(String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	/** Runs a command exactly as the README gives it and fails if the game rejects it. */
	private void readme(String command) {
		try {
			int result = server.getCommands().getDispatcher().execute(command,
					server.createCommandSourceStack().withEntity(player).withLevel(level).withPosition(player.position()));
			HostileWorld.LOGGER.info("HWTEST {} readme: /{} -> {}", result > 0 ? "PASS" : "FAIL", command, result);
			if (result <= 0) failures.add(command);
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			failures.add(command);
			HostileWorld.LOGGER.info("HWTEST FAIL readme: /{} -> {}", command, e.getMessage());
		}
	}

	private void as(String command) {
		cmd("execute as " + player.getUUID() + " at @s run " + command);
	}

	private String xyz(int x, int y, int z) {
		return (o.getX() + x) + " " + (o.getY() + y) + " " + (o.getZ() + z);
	}

	private void arena() {
		cmd("kill @e[type=!player]");
		cmd("fill " + xyz(-9, 0, -9) + " " + xyz(9, 9, 9) + " air");
		cmd("fill " + xyz(-9, -6, -9) + " " + xyz(9, -1, 9) + " stone");
		stand(0, 0, 0);
	}

	private void stand(int x, int y, int z) {
		player.snapTo(new Vec3(o.getX() + x + 0.5, o.getY() + y, o.getZ() + z + 0.5));
		player.setYRot(180);
		player.setOnGround(true);
		player.setHealth(20);
	}

	private boolean is(int x, int y, int z, Block block) {
		return level.getBlockState(o.offset(x, y, z)).is(block);
	}

	private <T extends Entity> List<T> near(Class<T> type) {
		return level.getEntitiesOfClass(type, new AABB(o).inflate(20));
	}

	private void breakBlock(int x, int y, int z) {
		player.gameMode.destroyBlock(o.offset(x, y, z));
	}

	private void arm(SabotageType type) {
		SabotageManager.arm(player, type);
	}

	@GameTest(maxTicks = 9000)
	public void everything(GameTestHelper context) {
		helper = context;
		level = context.getLevel();
		server = level.getServer();
		o = context.absolutePos(new BlockPos(0, 12, 0));

		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "tester"), false);
		player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND) {
			@Override
			public boolean isMemoryConnection() {
				return true;
			}
		};
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);

		at(1, "start", () -> {
			cmd("difficulty normal"); cmd("effect give " + player.getUUID() + " resistance 9999 4 true");
			arena();
			as("hostileworld status");
			player.getInventory().setItem(5, new ItemStack(Items.IRON_INGOT));
			player.getInventory().setItem(6, new ItemStack(Items.ENDER_EYE));
		});
		check(45, "milestones from inventory", () -> ThreatData.get(server).threat(player.getUUID()) == 2);
		at(1, "threat off", () -> as("hostileworld threat set 0"));
		check(1, "threat command", () -> ThreatData.get(server).threat(player.getUUID()) == 0);

		at(1, "pit start", () -> as("hostileworld trigger pit"));
		check(40, "pit opens", () -> is(0, -1, 0, Blocks.AIR) && is(1, -3, 1, Blocks.AIR) && is(0, -4, 0, Blocks.STONE));
		check(260, "pit closes", () -> is(0, -1, 0, Blocks.STONE) && is(1, -3, 1, Blocks.STONE));

		at(1, "flee", () -> {
			cmd("setblock " + xyz(2, -1, 0) + " iron_ore");
			arm(SabotageType.ORE_FLEE);
			breakBlock(2, -1, 0);
		});
		check(1, "ore flees and is not lost", () -> {
			int ores = 0;
			for (BlockPos p : BlockPos.betweenClosed(o.offset(-9, -6, -9), o.offset(9, 9, 9))) if (level.getBlockState(p).is(Blocks.IRON_ORE)) ores++;
			return is(2, -1, 0, Blocks.STONE) && ores == 1;
		});

		at(1, "decoy", () -> {
			arena();
			cmd("setblock " + xyz(2, 0, 0) + " iron_ore");
			arm(SabotageType.ORE_DECOY);
			breakBlock(2, 0, 0);
		});
		check(35, "ore decoy silverfish", () -> !near(Silverfish.class).isEmpty());

		at(1, "tree", () -> {
			arena();
			tree();
			arm(SabotageType.TREE_FALL);
			breakBlock(3, 0, 0);
		});
		check(33, "tree throws logs", () -> !near(FallingBlockEntity.class).isEmpty());
		at(60, "tnt", () -> {
			arena();
			tree();
			arm(SabotageType.TREE_TNT);
			breakBlock(3, 0, 0);
		});
		check(35, "tree drops tnt", () -> !near(PrimedTnt.class).isEmpty());
		check(75, "tnt leaves blocks alone", () -> near(PrimedTnt.class).isEmpty() && is(0, -1, 0, Blocks.STONE) && is(1, -1, 0, Blocks.STONE));

		at(1, "alert", () -> {
			arena();
			cmd("summon zombie " + xyz(6, 0, 6) + " {NoAI:1b}");
			as("hostileworld trigger mob_alert");
		});
		check(35, "mob alert", () -> near(Zombie.class).stream().anyMatch(z -> z.getTarget() == player));

		at(1, "chest", () -> {
			arena();
			cmd("setblock " + xyz(1, 0, 0) + " chest");
			arm(SabotageType.CHEST_LOCK);
			open();
		});
		check(1, "chest locks", () -> player.containerMenu == player.inventoryMenu);
		at(1, "sneak open", () -> {
			player.setShiftKeyDown(true);
			open();
			player.setShiftKeyDown(false);
		});
		check(1, "sneaking opens it", () -> player.containerMenu != player.inventoryMenu);
		at(215, "mimic", () -> {
			player.closeContainer();
			arena();
			cmd("setblock " + xyz(1, 0, 0) + " chest");
			arm(SabotageType.CHEST_MIMIC);
			open();
		});
		check(35, "mimic appears, chest stays", () -> is(1, 0, 0, Blocks.CHEST)
				&& near(Zombie.class).stream().anyMatch(z -> z.isBaby() && z.hasCustomName()));

		at(1, "eye", () -> {
			arena();
			player.setXRot(-30);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_EYE, 3));
			arm(SabotageType.EYE_MISLEAD);
			player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
		});
		check(2, "eye misleads", () -> near(EyeOfEnder.class).size() == 1 && player.getMainHandItem().getCount() == 2);
		at(1, "ambush", () -> {
			arena();
			arm(SabotageType.EYE_AMBUSH);
			player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
		});
		check(35, "eye ambush", () -> !near(Mob.class).isEmpty());

		at(1, "bed", () -> {
			arena();
			bed();
			arm(SabotageType.BED_WAKE);
			player.startSleeping(o.offset(2, 0, 1));
		});
		check(35, "bed wakes player", () -> !player.isSleeping());
		at(1, "bed explode", () -> {
			arena();
			bed();
			arm(SabotageType.BED_EXPLODE);
			player.startSleeping(o.offset(2, 0, 1));
		});
		check(12, "bed blast wakes player early", () -> !player.isSleeping());
		check(60, "bed blast leaves blocks alone", () -> !is(2, 0, 1, Blocks.AIR) && is(2, -1, 1, Blocks.STONE));

		at(1, "portal", () -> {
			arena();
			cmd("fill " + xyz(3, 0, 3) + " " + xyz(6, 4, 3) + " obsidian");
			cmd("fill " + xyz(4, 1, 3) + " " + xyz(5, 3, 3) + " nether_portal[axis=x]");
			SabotageManager.arm(player, SabotageType.PORTAL_FLICKER);
			Sabotages.portalFlicker(player, o.offset(4, 1, 3));
		});
		check(35, "portal goes out", () -> is(4, 1, 3, Blocks.AIR) && is(5, 3, 3, Blocks.AIR));
		check(260, "portal relights", () -> is(4, 1, 3, Blocks.NETHER_PORTAL) && is(5, 3, 3, Blocks.NETHER_PORTAL));

		at(1, "water", () -> {
			arena();
			cmd("fill " + xyz(-3, -2, -3) + " " + xyz(3, -1, 3) + " water");
			stand(0, 4, 0);
			arm(SabotageType.WATER_FREEZE);
			Sabotages.waterFreeze(player);
		});
		check(2, "water freezes", () -> is(0, -1, 0, Blocks.FROSTED_ICE));
		at(1, "leave water", () -> stand(8, 0, 8));
		check(320, "water thaws", () -> is(0, -1, 0, Blocks.WATER));

		at(1, "lava", () -> {
			arena();
			cmd("fill " + xyz(-9, 0, -9) + " " + xyz(9, 5, 9) + " stone");
			cmd("fill " + xyz(0, 0, -3) + " " + xyz(0, 1, 9) + " air");
			stand(0, 0, 0);
			as("hostileworld trigger lava_seal");
		});
		check(35, "lava seals tunnel", () -> is(0, 0, 5, Blocks.LAVA) || is(0, 0, 6, Blocks.LAVA) || is(0, 0, 7, Blocks.LAVA));
		check(420, "lava drains", () -> {
			for (int z = -3; z <= 9; z++) if (!is(0, 0, z, Blocks.AIR)) return false;
			return true;
		});

		at(1, "base", () -> {
			arena();
			as("hostileworld base set");
			as("hostileworld trigger pit");
		});
		check(40, "base is protected", () -> is(0, -1, 0, Blocks.STONE) && ThreatData.get(server).isProtected(level, o));
		at(1, "misc commands", () -> {
			as("hostileworld base clear");
			as("hostileworld trigger whisper");
			as("hostileworld tone playful");
			as("hostileworld trigger whisper");
			as("hostileworld reload");
			as("hostileworld status");
		});
		at(1, "readme basics", () -> {
			arena();
			for (String c : new String[] {"gamemode creative @s", "gamemode survival @s", "difficulty easy", "difficulty normal", "time set night", "time set day",
					"give @s oak_log", "give @s cobblestone", "give @s iron_ingot", "give @s blaze_rod", "give @s ender_pearl", "give @s ender_eye 8",
					"give @s diamond_pickaxe", "give @s diamond_axe", "give @s red_bed", "effect give @s instant_health 1 5", "clear @s",
					"hostileworld status", "hostileworld threat set 10", "hostileworld threat auto", "hostileworld threat reset",
					"hostileworld tone horror", "hostileworld base set", "hostileworld base clear"}) readme(c);
			for (SabotageType t : SabotageType.values()) if (t.armHint() != null) readme("hostileworld trigger " + t.id());
			for (SabotageType t : SabotageType.values()) SabotageManager.session(player);
			SabotageManager.forget(player);
			as("hostileworld threat set 0");
		});
		at(1, "readme ore", () -> {
			readme("fill ~2 ~-3 ~-3 ~8 ~2 ~3 stone");
			readme("setblock ~2 ~ ~ diamond_ore");
			readme("hostileworld trigger ore_flee");
			breakBlock(2, 0, 0);
		});
		check(1, "readme ore flees", () -> is(2, 0, 0, Blocks.STONE));
		at(1, "readme portal", () -> {
			arena();
			readme("fill ~3 ~ ~3 ~6 ~4 ~3 obsidian");
			readme("fill ~4 ~1 ~3 ~5 ~3 ~3 nether_portal[axis=x]");
			readme("setblock ~2 ~ ~ chest");
		});
		check(2, "readme portal stands", () -> is(4, 1, 3, Blocks.NETHER_PORTAL) && is(5, 3, 3, Blocks.NETHER_PORTAL));
		at(1, "readme grasp", () -> {
			arena();
			cmd("fill " + xyz(-9, -1, -9) + " " + xyz(9, -1, 9) + " grass_block");
			readme("summon husk ~5 ~ ~5");
			near(Zombie.class).forEach(z -> z.setTarget(player));
			readme("hostileworld trigger grasp");
			Sabotages.grasp(player);
		});
		check(20, "grasp slows player", () -> player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS));
		at(1, "readme water", () -> {
			arena();
			cmd("fill " + xyz(-3, -3, -3) + " " + xyz(3, -1, 3) + " water");
			readme("hostileworld trigger water_freeze");
			readme("tp @s ~ ~7 ~");
		});
		at(1, "readme lava", () -> {
			arena();
			readme("fill ~-6 18 ~-12 ~6 26 ~12 stone");
			readme("fill ~ 21 ~-10 ~ 22 ~10 air");
			readme("tp @s ~ 21 ~ 180 0");
			readme("hostileworld trigger lava_seal");
		});
		at(35, "readme lava check", () -> {
			boolean lava = false;
			for (int z = 5; z <= 7; z++) lava |= level.getBlockState(player.blockPosition().offset(0, 0, z)).is(Blocks.LAVA);
			HostileWorld.LOGGER.info("HWTEST {} readme lava appears", lava ? "PASS" : "FAIL");
			if (!lava) failures.add("readme lava");
		});
		clock += 5;
		context.runAfterDelay(clock, () -> {
			HostileWorld.LOGGER.info("HWTEST DONE failures={}", failures);
			context.assertTrue(failures.isEmpty(), "Failed: " + failures);
			context.succeed();
		});
	}

	private void tree() {
		cmd("fill " + xyz(3, 0, 0) + " " + xyz(3, 5, 0) + " oak_log");
		cmd("fill " + xyz(2, 6, -1) + " " + xyz(4, 6, 1) + " oak_leaves");
	}

	private void bed() {
		cmd("setblock " + xyz(2, 0, 2) + " red_bed[part=foot,facing=north]");
		cmd("setblock " + xyz(2, 0, 1) + " red_bed[part=head,facing=north]");
	}

	private void open() {
		BlockPos pos = o.offset(1, 0, 0);
		player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos), Direction.WEST, pos, false));
	}
}
