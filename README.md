# HostileWorld

A Fabric mod for Minecraft 26.4 and 26.4.1. The world watches your progress and tries to stop you reaching the Ender Dragon.

The mod runs on the server side only. In singleplayer, install it as normal. On a server, only the server needs it.

## Build

1. Install a **Java 25** JDK, for example from https://adoptium.net. Check it with `java -version`.
2. Open a terminal in this folder and run:
   - Windows: `gradlew.bat build`
   - macOS or Linux: `chmod +x gradlew`, then `./gradlew build`
3. The first build downloads Gradle and Minecraft, so it needs an internet connection.
4. The mod is `build/libs/hostileworld-1.0.0.jar`. Ignore the `-sources.jar`.

To test without installing anything, run `gradlew.bat runClient` or `./gradlew runClient`.

### Build on GitHub instead

Every change to this repository builds the mod automatically. Open the **Actions** tab, choose the newest run with a
green tick and download **HostileWorld-mod** under Artifacts. To build again by hand, use **Run workflow**.

## Install

1. Run the Fabric installer from https://fabricmc.net/use and choose 26.4 or 26.4.1, with loader 0.20.1 or newer.
2. Put two files in the `mods` folder: `hostileworld-1.0.0.jar`, and Fabric API `0.170.1+26.4.1` or a newer 26.4 build.
   - Windows: `%appdata%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
3. Start the Fabric profile.

**Back up any world you care about first.** Use a new world for testing.

## Commands

| Command | Who | What it does |
|---|---|---|
| `/hostileworld status` | everyone | Shows threat, milestones and base |
| `/hostileworld base set` / `clear` | everyone | Protects a square around you, at every height |
| `/hostileworld trigger <event>` | operator | Fires an event, or arms it for your next matching action |
| `/hostileworld threat set <0-10>` | operator | Fixes your threat level |
| `/hostileworld threat auto` | operator | Threat follows your progress again |
| `/hostileworld threat reset` | operator | Forgets your progress |
| `/hostileworld tone horror` / `playful` | operator | Changes whispers and sounds |
| `/hostileworld reload` | operator | Rereads the config |

In singleplayer, "operator" means cheats are on.

## Test the events

Triggers skip chance, cooldown and threat. They never work inside a protected base.

| Event | How to see it | How to beat it |
|---|---|---|
| `whisper` | Fires at once | Harmless |
| `pit` | Fires at once on thick natural ground | Walk away before the ground opens |
| `lava_seal` | Fires at once in an Overworld tunnel at Y 50 or lower, 5 clear blocks behind you | Keep going, or wait: the lava goes away |
| `mob_alert` | Fires at once if an idle hostile mob is within 24 blocks | Run, or fight in a doorway |
| `ore_flee` | Mine any ore | Follow the cloud trail to the ore |
| `ore_decoy` | Mine any ore | Step back before the silverfish appear |
| `tree_fall`, `tree_tnt` | Break the lower trunk of a natural tree | Step away from the tree |
| `water_freeze` | Fall more than 2 blocks towards water | The ice never appears if the fall would nearly kill you |
| `grasp` | Sprint over grass while a mob chases you | Step onto bare ground |
| `bed_wake` | Sleep | Try again: your respawn point is already set |
| `bed_explode` | Sleep | You are woken early. Run |
| `portal_flicker` | Step into a Nether portal | Wait: the portal relights itself |
| `eye_mislead` | Throw an Eye of Ender in the Overworld | Angry particles mean the eye is lying |
| `eye_ambush` | Throw an Eye of Ender in the Overworld | Move before the mobs arrive |
| `chest_lock`, `chest_mimic` | Open a chest or barrel | Sneak while you open it |

## Threat

Each milestone adds 1: wood, stone, iron, the Nether, blaze rod, ender pearl, Eye of Ender and the stronghold.
Entering the End adds 2, for a maximum of 10. Threat is saved in the world, separately for each player.

## Config

`config/hostileworld.json` is created on the first start. Run `/hostileworld reload` after editing it.

- Each entry under `events` has `enabled`, `chance` (0 to 1), `cooldownSeconds` and `minThreat`.
- `maxThreatLevel` caps the threat.
- `telegraphTicks` sets the warning time (20 ticks = 1 second).
- `baseProtection` and `baseRadius` control the safe zone.
- `explosionsBreakBlocks` is off by default, so blasts hurt players and mobs but not builds.
- `tone` is `HORROR` or `PLAYFUL`.

## Performance

- Checks are staggered per player: movement every 2 ticks, portals every 5, inventory every 40, structures every 100.
- There are no chunk scans. Each event looks at a small fixed area, at most a few hundred blocks, only when it fires.
- Block checks and changes skip unloaded chunks.
- Mob searches are limited to 16-32 blocks, with caps on mobs spawned and alerted.
- New events pause while the average tick is slower than `pauseAboveMspt` (42 ms by default).

## Known limits

- Pits, lava, ice and dark portals are put back after `terrainRestoreSeconds`, and also when the world closes normally.
  If the game crashes in that window, that one change stays.
- Logs thrown by `tree_fall` and ore moved by `ore_flee` stay where they land.
- Only wooden chests, trapped chests and barrels are affected, not copper chests or shulker boxes.
