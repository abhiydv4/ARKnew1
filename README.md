# MinecraftARK 0.1.0

ARK-inspired survival plugin for **Paper 26.2** and **Java 25**.
Developer: Abhishekydv.

> **Development status:** early playable foundation. This is not a complete ARK: Survival Evolved recreation. A successful GitHub Actions build confirms compilation and artifact packaging only; it does not replace live-server testing.

## Current implementation

### Player survival and progression
- Player profiles, XP, leveling, and a configurable level cap.
- Nine survivor attributes: health, stamina, oxygen, food, water, weight, melee, speed, and crafting.
- Stat point allocation and engram point tracking.
- Engram unlock rules.
- Weight-based movement effects.
- Survival values and an action-bar HUD with a player toggle.
- Resource gathering, custom items, and timed configurable recipes.

### In-game menu
The `/mark menu` command opens a Minecraft inventory-based menu with:
- Survivor Stats
- Engram Unlocks
- Crafting
- Creature Catalogue

The menu uses standard Paper inventory UI. It is an ARK-inspired navigation interface, not ARK's original 3D interface.

### Creature foundation
- Creature definitions are loaded from `creatures.yml`.
- Current sample entries: Dodo, Parasaur, Raptor, Trike, and Rex.
- Admin command: `/mark spawn <creature> [level]`.
- Spawned creatures use configurable vanilla Minecraft entity stand-ins, with a custom name, level, health scaling, and persistent entity metadata.
- Spawned creatures are marked persistent and configured not to despawn from distance where the entity type supports that behavior.
- Metadata records the creature ID, level, and player who created the spawn. This is spawn attribution, not taming or ownership.
- World-save and restart persistence still require live Paper verification.
- These are not custom dinosaur models or full ARK creature AI.

### Experimental taming prototype (feature branch)
The `feature/ark-taming-foundation` branch adds an initial knockout/taming slice for configured creature stand-ins:
- Damage adds prototype torpor; torpor drains over time.
- At the prototype knockout threshold, the creature is immobilized.
- Feed a knocked-out creature sweet berries to increase taming progress.
- At 100%, the tamer UUID is stored on the creature.
- If torpor drains below the threshold before taming completes, the creature wakes up.

These are temporary MinecraftARK prototype rules, not official ARK balance. Sweet berries are a temporary food stand-in. Narcotics, species-specific food preferences, taming effectiveness, a taming UI, and follow/command behavior are not included yet. This feature branch must pass CI and live Paper testing before merge or server use.

## Commands

| Command | Access |
|---|---|
| `/mark help`, `version`, `menu`, `stats`, `hud` | Everyone |
| `/mark upgrade <stat>`, `engrams`, `learn <id>`, `recipes`, `craft <id>` | Everyone |
| `/mark spawn <creature> [level]` | `minecraftark.spawn` (operator by default) |
| `/mark stats <player>` | `minecraftark.admin` |
| `/mark reload` | `minecraftark.reload` |
| `/mark give <player> <item> [amount]` | `minecraftark.give` |
| `/mark level <player> <level>`, `xp <player> <amount>` | `minecraftark.level` |
| `/mark setstat <player> <stat> <points>` | `minecraftark.admin` |
| `/mark debug` | `minecraftark.debug` |

## Configuration

The plugin ships YAML configuration files for:
- `config.yml`
- `stats.yml`, `leveling.yml`, `survival.yml`, `hud.yml`
- `items.yml`, `resources.yml`, `recipes.yml`, `engrams.yml`
- `creatures.yml`, `messages.yml`

Recipe and balance values are MinecraftARK project values unless explicitly verified against ARK: Survival Evolved. Do not assume every value currently matches the original game.

## Build with GitHub Actions

Requirements for a local build: JDK 25 and internet access.

```bash
./gradlew clean build
```

Output: `build/libs/MinecraftARK.jar`.

Workflow: `.github/workflows/build.yml`. Check the repository's Actions tab. Download the `MinecraftARK` artifact only from a successful run. Failed runs upload a `build-log` artifact when available.

## Install and test

1. Use a disposable test server running Paper 26.2 with Java 25.
2. Back up the server.
3. Put `MinecraftARK.jar` in the server's `plugins/` folder.
4. Start the server and check the console for errors.
5. In game, test `/mark menu`, navigate each menu page, and test the available commands.
6. As an operator, test `/mark spawn dodo 1` and the other configured creature IDs.
7. Test whether spawned creatures remain after chunk unload, server restart, and plugin reload.
8. Report console errors and unexpected behavior before using this on a production server.

A CI build does not prove that every feature works on a live server. Live Paper testing is still required.

## Geyser and Floodgate

The plugin uses server-side Paper mechanics and does not require a client-side Java mod. Bedrock participation through Geyser/Floodgate is intended, but compatibility of the exact Paper, Geyser, Floodgate, and Bedrock versions and the inventory UI must be verified on the actual server. Crossplay has not yet been confirmed for this project.

## Roadmap

- [ ] Live-server test of the menu, commands, recipes, and creature spawning
- [ ] Verify creature persistence across chunk unload and restart
- [ ] Knockout and passive taming, torpor, narcotics, and food preferences
- [ ] Saddles and riding
- [ ] Eggs, incubation, breeding, imprinting, and mutations
- [ ] ARK-accurate engram progression and verified recipe data
- [ ] Crafting stations, tribes, supply drops, caves, artifacts, and bosses
- [ ] Java/Bedrock compatibility testing


### Taming prototype additions
- A custom Narcotic item can be crafted at a Cauldron after unlocking the Narcotics engram (prototype recipe: five Narcoberries and one Spoiled Meat).
- Right-click a wild configured creature with Narcotic to add torpor; the prototype currently adds 20 torpor per item.
- Sweet Berries remain the temporary taming food and add 10% progress per item after knockout.
- These values and recipes are temporary MinecraftARK balance, not official ARK values. Species-specific food preferences, configurable torpor curves, taming effectiveness, narcotic duration/drain management, and dedicated UI remain future work.
