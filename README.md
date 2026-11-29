# MinecraftARK 0.1.0

ARK-inspired survival plugin for **Paper 26.2** and **Java 25**.
Developer: Abhishekydv.

> **Development status:** early playable foundation. This is not a complete ARK: Survival Evolved recreation. A successful GitHub Actions build confirms compilation and artifact packaging only; it does not replace live-server testing.

## विकास प्रगति (हिंदी)

यह सेक्शन MinecraftARK में अब तक पूरे हुए काम और बाकी काम की स्थिति दिखाता है। चेकलिस्ट केवल repository में मौजूद code और GitHub Actions की स्थिति पर आधारित है। लाइव सर्वर पर जाँचे बिना किसी feature को gameplay-tested नहीं माना जाएगा।

### अब तक पूरा हुआ

- [x] Paper 26.2 और Java 25 के लिए Gradle plugin project और GitHub Actions build pipeline
- [x] Player stats, XP/level progression, engrams और weight foundation
- [x] Resource gathering, custom items और configurable crafting recipes
- [x] Inventory आधारित मुख्य menu: Stats, Engrams, Crafting और Creature Catalogue
- [x] Dodo, Parasaur, Raptor, Trike और Rex के configurable creature stand-ins और metadata
- [x] Knockout/torpor और taming progress का शुरुआती prototype
- [x] Narcoberry, Spoiled Meat, Narcotic और Raw Meat के custom items; Narcotics engram/recipe
- [x] Torpor threshold, torpor gain/drain और taming progress की configuration
- [x] Species-wise food preferences की शुरुआती configuration
- [x] Feature branch का GitHub Actions Build #40 सफल

### अभी चल रहा काम

- [ ] Taming food acceptance और item consumption का code review तथा edge-case checks
- [ ] Taming effectiveness और narcotic/torpor timing को बेहतर बनाना
- [ ] ARK-style taming progress inventory UI
- [ ] Creature Follow और Stay commands
- [ ] Tamed creature ownership और owner-only interaction rules
- [ ] Dedicated Paper test server पर knockout, feeding, wake-up और restart tests

### अभी बाकी बड़े milestones

- [ ] Saddles और creature riding
- [ ] Eggs, incubation, breeding, imprinting और mutations
- [ ] ARK के verified engram levels, point costs और crafting recipes
- [ ] Crafting stations, tribes, supply drops, caves, artifacts और bosses
- [ ] Geyser/Floodgate के साथ Java और Bedrock compatibility tests

**वर्तमान स्थिति:** Pull Request #5 merge हो चुका है। उसके बाद के taming/Narcotics/configuration बदलाव अभी `feature/ark-taming-foundation` branch पर हैं। Build #40 compile और package सफल होने की पुष्टि करता है, लेकिन ऊपर दिए live-server tests अभी बाकी हैं।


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

These are temporary MinecraftARK prototype rules, not official ARK balance. Sweet berries remain a fallback only when no species food preference is configured. Narcotics and configurable species-specific food preferences are now present on the feature branch. Taming effectiveness, a dedicated taming UI, follow/command behavior, and live Paper testing remain outstanding. The current branch has passed CI, but must still be tested on a disposable Paper server before production use.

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
- Creatures accept the custom food item IDs configured for their species in `config.yml`; each accepted item adds the configured taming progress. Sweet Berries are only the fallback when a creature has no food preference configured.
- These values and recipes are temporary MinecraftARK balance, not official ARK values. Species-specific food preferences, configurable torpor curves, taming effectiveness, narcotic duration/drain management, and dedicated UI remain future work.
