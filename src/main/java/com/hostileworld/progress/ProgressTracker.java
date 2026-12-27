package com.hostileworld.progress;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;

import com.hostileworld.sabotage.PlayerSession;
import com.hostileworld.sabotage.Sabotages;
import com.hostileworld.sabotage.Whispers;
import com.hostileworld.util.WorldUtil;

/** Detects milestones by looking at what the player carries and where they stand. */
public final class ProgressTracker {
	private ProgressTracker() {
	}

	/** Runs every two seconds per player. */
	public static void checkInventory(ServerPlayer player, ThreatData data) {
		PlayerThreat threat = data.player(player.getUUID());
		if (threat.isComplete()) return;

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.isEmpty()) continue;

			if (stack.is(WorldUtil.ITEM_LOGS)) unlock(player, data, Milestone.WOOD);
			else if (stack.is(WorldUtil.ITEM_STONE)) unlock(player, data, Milestone.STONE);
			else if (stack.is(Items.IRON_INGOT) || stack.is(Items.IRON_PICKAXE)) unlock(player, data, Milestone.IRON);
			else if (stack.is(Items.BLAZE_ROD)) unlock(player, data, Milestone.BLAZE_ROD);
			else if (stack.is(Items.ENDER_PEARL)) unlock(player, data, Milestone.ENDER_PEARL);
			else if (stack.is(Items.ENDER_EYE)) unlock(player, data, Milestone.EYE_OF_ENDER);
		}

		if (player.level().dimension() == Level.NETHER) unlock(player, data, Milestone.NETHER);
		if (player.level().dimension() == Level.END) unlock(player, data, Milestone.THE_END);
	}

	/** Runs every five seconds per player. Alerts nearby mobs once each time a fortress or stronghold is entered. */
	public static void checkStructure(ServerPlayer player, ThreatData data, PlayerSession session) {
		ServerLevel level = player.level();
		boolean nether = level.dimension() == Level.NETHER;
		boolean inside = false;

		if (nether || level.dimension() == Level.OVERWORLD) {
			var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(),
					holder -> holder.is(nether ? BuiltinStructures.FORTRESS : BuiltinStructures.STRONGHOLD));
			inside = start != null && start.isValid();
		}

		if (inside && !session.inStructure) {
			if (!nether) unlock(player, data, Milestone.STRONGHOLD);
			Sabotages.mobAlert(player, player.blockPosition());
		}

		session.inStructure = inside;
	}

	private static void unlock(ServerPlayer player, ThreatData data, Milestone milestone) {
		if (data.unlock(player.getUUID(), milestone)) Whispers.milestone(player, milestone);
	}
}
