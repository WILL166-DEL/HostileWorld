# HostileWorld

A Minecraft mod where the world is alive. It watches your progress and tries to stop you reaching the Ender Dragon.

- [What you need](#what-you-need)
- [Install it](#install-it)
- [Test it in 5 minutes](#test-it-in-5-minutes)
- [Test every event](#test-every-event)
- [Test the threat level](#test-the-threat-level)
- [All commands](#all-commands)
- [If something goes wrong](#if-something-goes-wrong)

## What you need

| | Version | Needed? |
|---|---|---|
| Minecraft: Java Edition | 26.4 or 26.4.1 | Yes |
| [Fabric Loader](https://fabricmc.net/use) | 0.20.1 or newer | Yes |
| [Fabric API](https://modrinth.com/mod/fabric-api) | 0.170.1+26.4.1, or a newer build for 26.4 | **Yes. This is the only other mod you need** |
| Java | 25 | Yes. Most launchers install it for you |

No other mods, resource packs or data packs are needed. It does not work on Forge, NeoForge or Bedrock Edition.

**Playing with friends:** only the server, or the player hosting the world, needs HostileWorld and Fabric API.
Friends can join without either, as long as they use the same Minecraft version as the host.

## Install it

1. In your launcher, install and select **Fabric** for Minecraft 26.4 or 26.4.1.
2. Get the mod: open the **Actions** tab of this repository, choose the newest `main` run with a green tick, and
   download **HostileWorld-mod** under Artifacts. You must be signed in to GitHub.
3. Unzip that download. Inside is `hostileworld-1.0.0.jar`.
4. Put `hostileworld-1.0.0.jar` and the Fabric API `.jar` in the `mods` folder inside your game folder.
   On Windows this is usually `%appdata%\.minecraft\mods`.
5. Start the game with the Fabric version you selected.

## Test it in 5 minutes

Create a **new** world: **Survival** mode, with **Allow Commands** switched **on**. Do not test in a world you care about.

Stand on open, flat ground and press `T` to type each command.

1. Check that the mod is running. You should see your threat level and milestones.
   ```
   /hostileworld status
   ```
2. Stop random events, so that only the ones you trigger happen.
   ```
   /hostileworld threat set 0
   ```
3. Make the world speak. Red text appears above your hotbar, with a sound.
   ```
   /hostileworld trigger whisper
   ```
4. Open the ground. You get a warning, then a pit opens 1.5 seconds later. It closes by itself after about 12 seconds
   once nobody is inside.
   ```
   /hostileworld trigger pit
   ```
5. Lock a chest. Right-click it: it stays shut. Now hold Shift and right-click with an empty hand: it opens.
   ```
   /setblock ~2 ~ ~ chest
   /hostileworld trigger chest_lock
   ```

If all five work, the mod is installed correctly.

## Test every event

Do these in **Survival** mode, with threat set to 0 as in step 2 above.

There are two kinds of event:

- **Instant:** happens as soon as you run the command.
- **Armed:** the command gets the event ready, then you do the action to set it off.

Triggers ignore chance, cooldowns and threat, but they never work inside a protected base.

### Get your test kit

```
/gamemode survival @s
/difficulty normal
/give @s diamond_pickaxe
/give @s diamond_axe
/give @s red_bed
/give @s ender_eye 8
```

To heal between tests: `/effect give @s instant_health 1 5`

### Instant events

| Command | Set up first | What should happen |
|---|---|---|
| `/hostileworld trigger whisper` | Nothing | A message and a sound |
| `/hostileworld trigger pit` | Stand on natural ground at least 4 blocks thick | A 3x3 pit, 3 blocks deep, opens under you |
| `/hostileworld trigger mob_alert` | `/summon husk ~5 ~ ~5` and run the trigger straight away. If the husk has already noticed you, the command says it could not start | The mob comes for you |
| `/hostileworld trigger lava_seal` | Build the test tunnel below | Lava blocks the tunnel behind you, then drains away |

**Test tunnel for `lava_seal`.** This replaces a block of ground beneath you and moves you into it.
Run all four, and do not turn round:

```
/fill ~-6 18 ~-12 ~6 26 ~12 stone
/fill ~ 21 ~-10 ~ 22 ~10 air
/tp @s ~ 21 ~ 180 0
/hostileworld trigger lava_seal
```

Wait two seconds, then look behind you.

### Armed events

| Command | Then do this | What should happen |
|---|---|---|
| `/hostileworld trigger ore_flee` | Mine the ore (setup below) | The ore turns to stone and moves up to 3 blocks away. A cloud trail shows where |
| `/hostileworld trigger ore_decoy` | Mine any ore | You keep the ore, but silverfish come out |
| `/hostileworld trigger tree_fall` | Break the bottom log of a natural tree | Logs fall towards you |
| `/hostileworld trigger tree_tnt` | Break the bottom log of a natural tree | TNT drops on you. The blast does not break blocks |
| `/hostileworld trigger chest_lock` | Right-click a chest | It stays shut for 10 seconds, unless you sneak |
| `/hostileworld trigger chest_mimic` | Right-click a chest that is not locked | A small zombie called Mimic jumps out |
| `/hostileworld trigger bed_wake` | Run `/time set night`, then sleep | You are woken up |
| `/hostileworld trigger bed_explode` | Run `/time set night`, then sleep | You are woken, then the bed area explodes 2 seconds later. **Run** |
| `/hostileworld trigger portal_flicker` | Walk into a Nether portal (setup below) | The portal goes out, then relights after about 12 seconds |
| `/hostileworld trigger eye_mislead` | Throw an Eye of Ender in the Overworld | It flies the wrong way, with angry particles around you |
| `/hostileworld trigger eye_ambush` | Throw an Eye of Ender in the Overworld | Two or three mobs appear near you |
| `/hostileworld trigger grasp` | Run `/summon husk ~5 ~ ~5`, let it chase you, then sprint over grass | You are slowed for 3 seconds |
| `/hostileworld trigger water_freeze` | Stand in a lake or pool, then run `/tp @s ~ ~7 ~` | Ice forms under you as you fall. It thaws after about 12 seconds |

**Ore setup.** This makes a stone wall beside you with one diamond ore in it:

```
/fill ~2 ~-3 ~-3 ~8 ~2 ~3 stone
/setblock ~2 ~ ~ diamond_ore
```

**Portal setup.** This makes a lit portal beside you:

```
/fill ~3 ~ ~3 ~6 ~4 ~3 obsidian
/fill ~4 ~1 ~3 ~5 ~3 ~3 nether_portal[axis=x]
```

## Test the threat level

In normal play, events happen by themselves, and more often as your threat rises.

1. Return to normal, and forget any earlier progress:
   ```
   /clear @s
   /hostileworld threat reset
   ```
2. Give yourself some progress. A message appears for each new milestone within 2 seconds.
   ```
   /give @s oak_log
   /give @s cobblestone
   /give @s iron_ingot
   /give @s blaze_rod
   /give @s ender_pearl
   /give @s ender_eye
   ```
3. Run `/hostileworld status`. It should show **6/10**.
4. To see the world at its worst, run `/hostileworld threat set 10` and play for 10 minutes.

| Milestone | Threat |
|---|---|
| Wood, stone, iron, blaze rod, ender pearl, Eye of Ender | +1 each |
| Entering the Nether | +1 |
| Finding the stronghold | +1 |
| Entering the End | +2 |

Nothing happens by itself for the first 60 seconds after you join or respawn, in Creative mode, when you have
3 hearts or fewer, or after the dragon has died.

### Test base protection

```
/hostileworld base set
/hostileworld trigger pit
```

The pit should **not** open. Run `/hostileworld base clear` to carry on testing. After setting a base, you must wait
20 minutes before you can set another.

## All commands

| Command | Who can use it | What it does |
|---|---|---|
| `/hostileworld status` | Everyone | Shows threat, milestones and base |
| `/hostileworld base set` | Everyone | Protects 32 blocks around you from every event (Overworld only) |
| `/hostileworld base clear` | Everyone | Removes that protection |
| `/hostileworld trigger <event>` | Operators | Starts or arms an event |
| `/hostileworld threat set <0-10>` | Operators | Fixes your threat level |
| `/hostileworld threat auto` | Operators | Lets threat follow your progress again |
| `/hostileworld threat reset` | Operators | Forgets your progress |
| `/hostileworld tone horror` | Operators | Eerie messages and sounds (default) |
| `/hostileworld tone playful` | Operators | Funny messages and sounds |
| `/hostileworld reload` | Operators | Rereads the config file |

In singleplayer, "operator" means **Allow Commands** is on. On a server, run `op <player name>` in the server console.

## If something goes wrong

| Problem | Fix |
|---|---|
| The game closes and mentions `fabric-api` | Fabric API is missing from `mods`, or is for another Minecraft version |
| "Unknown command" for `/hostileworld` | The mod is not loaded. Check that you started the Fabric version and that the `.jar` is unzipped and in `mods` |
| `status` works but `trigger` does not | Commands are off. Make a new world with **Allow Commands** on |
| "Could not start ... here" | Read the rest of the message: it says what the event needs. Also try `/hostileworld base clear` |
| An armed event did not happen | Run its trigger again and repeat the action. Leaving the world clears armed events |
| Nothing happens in normal play | Run `/hostileworld status`. If threat is 0, run `/hostileworld threat auto` |

If the game crashes, the newest file in the `crash-reports` folder says why.

## Build it yourself

GitHub builds the mod after every change (see [Install it](#install-it)). To build on your own computer, install a
Java 25 JDK, open a terminal in this folder and run `gradlew.bat build` on Windows, or
`chmod +x gradlew && ./gradlew build` on Mac or Linux. The mod appears in `build/libs`.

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
