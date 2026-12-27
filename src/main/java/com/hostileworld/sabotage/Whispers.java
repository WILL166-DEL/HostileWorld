package com.hostileworld.sabotage;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import com.hostileworld.config.HostileConfig;
import com.hostileworld.config.HostileConfig.Tone;
import com.hostileworld.progress.Milestone;

/** Everything the world says. Plain text, so players without the mod installed can read it too. */
public final class Whispers {
	/** One line and one sound per tone. */
	private record Cue(String[] horror, String horrorSound, String[] playful, String playfulSound) {
	}

	private static final Map<SabotageType, Cue> CUES = new EnumMap<>(SabotageType.class);
	private static final Map<Milestone, String[]> MILESTONES = new EnumMap<>(Milestone.class);

	static {
		cue(SabotageType.ORE_FLEE, "block.sculk_shrieker.step", "block.note_block.flute",
				lines("It is not yours to take.", "The stone pulls its treasure away."),
				lines("Too slow!", "The ore has places to be."));
		cue(SabotageType.ORE_DECOY, "block.gravel.break", "block.note_block.bass",
				lines("Something was sleeping in there.", "The stone is crawling."),
				lines("Surprise filling!", "That ore came with extras."));
		cue(SabotageType.TREE_FALL, "entity.creaking.twitch", "entity.villager.no",
				lines("The tree remembers the axe.", "The trunk groans above you."),
				lines("Timber! No, the other way.", "The tree would like a word."));
		cue(SabotageType.TREE_TNT, "entity.tnt.primed", "entity.tnt.primed",
				lines("Something is hissing in the leaves.", "Do not stand beneath it."),
				lines("That is not an apple.", "The tree brought a gift. Run."));
		cue(SabotageType.PIT, "block.gravel.break", "block.note_block.didgeridoo",
				lines("The ground opens its mouth.", "Do not stand still."),
				lines("Mind the gap.", "The floor is on its break."));
		cue(SabotageType.LAVA_SEAL, "block.sculk_shrieker.shriek", "block.note_block.bass",
				lines("The way back is closing.", "Heat breathes on your neck."),
				lines("Exit closed for refurbishment.", "Hot stuff, coming through behind you!"));
		cue(SabotageType.WATER_FREEZE, "block.glass.break", "block.glass.break",
				lines("The water goes still.", "Cold takes the surface."),
				lines("Pool's closed.", "Hope you brought skates."));
		cue(SabotageType.GRASP, "block.roots.break", "block.vine.break",
				lines("Roots reach for your feet.", "The grass is holding on."),
				lines("The lawn wants a hug.", "Grass: 1. Shoelaces: 0."));
		cue(SabotageType.BED_WAKE, "entity.warden.heartbeat", "entity.villager.no",
				lines("You do not get to sleep.", "Something leans over the bed."),
				lines("Rise and shine!", "The mattress says no."));
		cue(SabotageType.BED_EXPLODE, "entity.tnt.primed", "entity.tnt.primed",
				lines("The bed is breathing. Get away from it.", "Something burns beneath the sheets."),
				lines("That is a very warm bed. Run!", "Your bed is about to have a moment."));
		cue(SabotageType.PORTAL_FLICKER, "block.portal.trigger", "block.portal.trigger",
				lines("The doorway forgets you.", "The portal is closing its eye."),
				lines("Have you tried turning it off and on again?", "Portal buffering..."));
		cue(SabotageType.EYE_MISLEAD, "entity.warden.nearby_close", "entity.witch.celebrate",
				lines("This one lies.", "The eye looks where I tell it to."),
				lines("Totally that way. Trust me.", "The eye is a bit lost."));
		cue(SabotageType.EYE_AMBUSH, "entity.warden.nearby_closer", "entity.witch.celebrate",
				lines("They saw it too.", "Every eye is on you now."),
				lines("You waved a glowing ball. Guess who noticed.", "Company's coming!"));
		cue(SabotageType.CHEST_LOCK, "block.chest.locked", "block.chest.locked",
				lines("It holds its lid shut. Sneak, and it may not notice.", "Not while I am watching you stand there."),
				lines("The chest is shy. Try sneaking.", "Closed for lunch. Tiptoe back later."));
		cue(SabotageType.CHEST_MIMIC, "block.chest.locked", "entity.witch.celebrate",
				lines("The lid moved first.", "It has teeth. Step back."),
				lines("That chest just licked its lips.", "Back away from the furniture."));
		cue(SabotageType.MOB_ALERT, "entity.warden.nearby_closest", "block.note_block.didgeridoo",
				lines("I have told them where you are.", "They are listening now."),
				lines("Oi! Everyone! Over here!", "I may have mentioned you to some friends."));
		cue(SabotageType.WHISPER, "ambient.cave", "block.note_block.flute",
				lines("I can feel you walking on me.", "You are further from home than you think.",
						"The dragon is mine.", "Turn back."),
				lines("Nice house. Shame if something happened to it.", "I'm not angry, just disappointed.",
						"Have you considered farming instead?", "The dragon says hi."));

		MILESTONES.put(Milestone.WOOD, lines("The first cut. I felt that.", "Ow. That was my favourite tree."));
		MILESTONES.put(Milestone.STONE, lines("You dig. I wake.", "Digging already? Rude."));
		MILESTONES.put(Milestone.IRON, lines("You have taken my bones.", "Iron? Someone's getting ideas."));
		MILESTONES.put(Milestone.NETHER, lines("You should not have opened that door.", "Oh good, you found the basement."));
		MILESTONES.put(Milestone.BLAZE_ROD, lines("You carry stolen fire.", "Put the hot stick back, please."));
		MILESTONES.put(Milestone.ENDER_PEARL, lines("They will want that back.", "That pearl had an owner, you know."));
		MILESTONES.put(Milestone.EYE_OF_ENDER, lines("Now I see what you want. No.", "Right. Now it's personal."));
		MILESTONES.put(Milestone.STRONGHOLD, lines("Not one step further.", "Who gave you this address?"));
		MILESTONES.put(Milestone.THE_END, lines("Then we end it here.", "Fine. Final round."));
	}

	private Whispers() {
	}

	private static String[] lines(String... lines) {
		return lines;
	}

	private static void cue(SabotageType type, String horrorSound, String playfulSound, String[] horror, String[] playful) {
		CUES.put(type, new Cue(horror, horrorSound, playful, playfulSound));
	}

	private static boolean playful() {
		return HostileConfig.get().tone == Tone.PLAYFUL;
	}

	static void warn(ServerPlayer player, SabotageType type, BlockPos pos) {
		Cue cue = CUES.get(type);
		String[] lines = playful() ? cue.playful() : cue.horror();
		say(player, lines[player.level().getRandom().nextInt(lines.length)]);
		sound(player.level(), pos, playful() ? cue.playfulSound() : cue.horrorSound());
	}

	public static void milestone(ServerPlayer player, Milestone milestone) {
		String[] lines = MILESTONES.get(milestone);
		// Chat rather than the action bar, so rising threat is never missed.
		player.sendSystemMessage(styled(lines[playful() ? 1 : 0]));
		sound(player.level(), player.blockPosition(), playful() ? "entity.villager.no" : "entity.warden.heartbeat");
	}

	static void defeated(ServerPlayer player) {
		player.sendSystemMessage(styled(playful() ? "Okay, okay. You win. Good game." : "...it is quiet now."));
	}

	static void say(ServerPlayer player, String line) {
		player.sendOverlayMessage(styled(line));
	}

	private static Component styled(String line) {
		return playful()
				? Component.literal(line).withStyle(ChatFormatting.GOLD)
				: Component.literal(line).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC);
	}

	/** An id missing from a future version simply plays nothing. */
	static void sound(ServerLevel level, BlockPos pos, String id) {
		SoundEvent sound = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
		level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundSource.AMBIENT, 1.0F, 0.8F);
	}
}
