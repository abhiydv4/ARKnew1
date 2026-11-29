# MinecraftARK 0.1.0

ARK-inspired survival plugin for **Paper 26.2** and **Java 25**.

🧑‍💻Developer: Abhishekydv.(Tactixop)


> **Development status:** early playable foundation. This is not a complete ARK: Survival Evolved recreation. A successful GitHub Actions build confirms compilation and artifact packaging only; it does not replace live-server testing.

## Development Progress

This table tracks implemented work, current development tasks, and remaining milestones. A successful CI build confirms compilation and packaging only. Features are not marked as gameplay-tested until they have been verified on a live Paper test server.

| Area | Status | Notes |
|---|---|---|
| Paper 26.2 / Java 25 project and Gradle build | Complete | GitHub Actions build pipeline is configured. |
| Player profiles, survivor stats, XP and leveling | Complete | Includes stat allocation, engram points, and weight effects. |
| Resource gathering, custom items and crafting | Complete | YAML-driven definitions and timed recipes are present. |
| Inventory-based main menu | Complete | Stats, Engrams, Crafting, and Creature Catalogue pages. |
| Creature foundation | Implemented | Dodo, Parasaur, Raptor, Trike, and Rex use configurable vanilla entity stand-ins. |
| Creature persistence | Implemented, needs live test | Creature ID, level, spawn attribution, and Male/Female sex metadata are stored on the entity; chunk-unload and restart behavior still need verification. |
| Knockout and torpor prototype | Implemented on feature branch | Torpor gain, drain, and knockout threshold are configurable. |
| Narcotics and species food preferences | Implemented on feature branch | Custom Narcotic and Raw Meat items; per-species food IDs are configurable. |
| Taming progress and ownership marker | Prototype | Taming progress is recorded and the tamer UUID is stored at completion. |
| Tamed creature player protection | Implemented on feature branch | Other players cannot directly damage or interact with another player's tamed creature. |
| Nearby Taming inventory page | Interactive prototype on feature branch | Shows creature status and opens a detail page with range-checked inventory actions. |
| Taming effectiveness indicator | Prototype | Nearby Taming page displays a configurable quality indicator; each accepted food reduces it by the configured amount. No bonus-level calculation yet. |
| Interactive taming detail page | Prototype on feature branch | Feed preferred food, apply Narcotic, refresh status, and toggle Follow / Stay for your own tamed creature. Live server testing pending. |
| Creature Follow / Stay behavior | Implemented on feature branch, needs live test | `/mark follow` and `/mark stay` control the nearest owned creature within 16 blocks. Follow movement runs every five ticks; Stay disables mob AI. |
| Species saddle items, Engrams and recipes | Implemented on feature branch | Parasaur, Raptor, Trike and Rex saddle definitions are configurable; live testing pending. |
| Saddle equip and mount prototype | Implemented on feature branch | Owner equips the matching saddle by right-clicking the tamed creature, then empty-hand right-clicks to mount; sneak to dismount. |
| Hide harvesting | Implemented on feature branch | Survival players receive 1–3 custom Hide when harvesting an animal; live testing pending. |
| Rider steering and stamina | Implemented prototype on feature branch | Paper player input steers mounted creatures; movement drains survivor stamina and sprinting costs more. Exhaustion stops horizontal movement. Walk and sprint speeds are configurable per species. Live Paper and Bedrock testing pending. |\n| Mounted creature combat and abilities | Implemented prototype on feature branch | Normal swing attacks hostile mobs, animals, and wild MinecraftARK creatures in front of the mount (but not tamed ARK creatures); sneak + swing activates Parasaur scan, Raptor pounce, Trike charge, or Rex roar. Attacks and abilities consume stamina and use configurable cooldowns. Live testing pending. |\n| Creature storage and carry weight | Implemented prototype on feature branch | Owner opens the nearest owned creature's 27-slot persistent inventory with `/mark inventory`; species carry limits are configurable and weighted using custom item weights or the vanilla-item default. Live testing pending. |
| Creature encumbrance and mount speed | Implemented prototype on feature branch | Stored cargo slows mounted movement above 50% of species capacity, up to a configurable 40% speed penalty at full capacity. Creature Detail shows current weight versus capacity. Applies to configured ground and flying mount movement. Live testing pending. |\n| Mounted animal harvesting | Implemented prototype on feature branch | When the owner kills an animal while riding their own saddled creature, the existing Hide drop is supplemented with 1–3 custom Raw Meat. Live testing pending. |
| Wyvern Nest | Prototype on feature branch | Craftable, placeable tagged barrel; right-click to collect one random configured Fire/Lightning/Poison/Ice Wyvern egg. Default respawn cooldown is 60 minutes. |
| Expanded dragon roster | Prototype on feature branch | Fire, Lightning, Poison, Ice, Tropical/Blood/Ember Crystal, Water, Forest, Corrupted, Brute, Alpha, Bone, Zombie and other event Wyvern variants, Voidwyrm and Dragon boss are registered. Fire/Lightning/Poison/Ice Wyvern eggs are custom items. A craftable Wyvern Nest produces a random Fire/Lightning/Poison/Ice egg on a configurable cooldown; incubating it raises an owned bareback-ridable Wyvern. Mounted Wyverns have elemental breath prototypes with species-specific effects. Wyverns are not knockout-tameable. All use vanilla entity stand-ins. |
| Breeding and egg hatching prototype | Implemented on feature branch | Sneak + right-click pairs compatible owned creatures. Both parents receive a persistent cooldown. The tagged egg incubates in its owner's inventory during online play, near a placed Egg Incubator and under configured light/ambient conditions, then spawns an owned offspring. Species-specific incubation durations are configurable. Wyvern egg items claim to the first online player who incubates them and hatch into an owned bareback-ridable Wyvern. Temperature remains a simplified light/weather/time index, not ARK's full thermal system. Offspring growth is a visual scale/name prototype and depends on the entity supporting the SCALE attribute. |
| ARK-verified engrams, recipes and progression | Not started | Requires careful source verification before implementation. |
| Crafting stations, tribes, supply drops, caves, artifacts and bosses | Not started | Later gameplay milestones. |
| Geyser / Floodgate compatibility | Not tested | Requires testing with the target server and Bedrock versions. |

### Current CI and branch status

- Pull Request #5 has been merged into `main`.
- The subsequent taming configuration and documentation updates are being developed on `feature/ark-taming-foundation`.
- Build #40 passed for the initial configurable taming and food-preference code.
- Build #47 passed after adding the Nearby Taming inventory page. Build #46 failed during the first UI iteration because of an invalid material constant and was corrected in Build #47.
- Earlier failed runs (#3, #4, #9–#11, #14–#21) belong to earlier development commits and were superseded by later successful builds. The only recent failure, Build #46, was fixed by Build #47.
- Builds #49 and #50 passed for owner protection and progress documentation. Builds #51–#53 passed for Follow / Stay code and scheduler changes; Build #54 passed for the progress-table update. Build #55 passed for the command reference update. Builds #56–#65 passed for taming effectiveness, interactive taming actions, creature detail UI, and documentation. Builds #66–#82 passed for Java 25 compilation, artifact packaging, taming range validation, saddles, hide harvesting, mounted input steering, stamina drain, and configuration. Builds #83–#88 passed for documentation and per-species speed settings. Builds #104–#106 passed for mounted combat targeting and documentation. Creature sex metadata and its UI display are the next breeding-foundation slice; CI is pending.
- Live Paper testing remains outstanding.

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
- Creature Catalogue, including current saddle and mounted combat controls

The menu uses standard Paper inventory UI. It is an ARK-inspired navigation interface, not ARK's original 3D interface.

### Creature foundation
- Creature definitions are loaded from `creatures.yml`.
- Current sample entries: Dodo, Parasaur, Raptor, Trike, and Rex.
- Admin command: `/mark spawn <creature> [level]`.
- Spawned creatures use configurable vanilla Minecraft entity stand-ins, with a custom name, level, health scaling, and persistent entity metadata.
- Spawned creatures are marked persistent and configured not to despawn from distance where the entity type supports that behavior.
- Metadata records the creature ID, level, sex, and player who created the spawn. Sex is assigned once and stored persistently; this is spawn attribution, not taming or ownership.
- World-save and restart persistence still require live Paper verification.
- These are not custom dinosaur models or full ARK creature AI.

### Saddle and riding prototype (feature branch)
- Species-specific custom saddle items are defined for Parasaur, Raptor, Trike, and Rex. Dodo has no saddle in this prototype.
- Saddle Engrams and timed crafting recipes are configured. Recipe costs are MinecraftARK prototype values, not verified official ARK recipes.
- Survival players receive 1–3 custom Hide when they kill an animal. Hide is used by the saddle recipes.
- The creature owner equips the matching saddle by right-clicking the tamed creature while holding that saddle. Empty-hand right-click mounts the creature; sneaking dismounts. Other players cannot mount another player's creature.
- Mounting supports basic directional input steering using Paper's player input API. Forward/back/strafe, sprint speed, and jump are applied to the vanilla entity stand-in.
- Mounted movement drains the survivor's Stamina stat every second while moving; sprinting uses a configurable multiplier. At zero stamina, horizontal movement and jumping stop. Normal survivor stamina regeneration is paused while mounted, then resumes after dismount. Walk and sprint speeds are configurable per species.
- A normal swing performs a basic forward attack against hostile mobs and animals. Sneak + swing activates the mounted species ability: Parasaur scans nearby hostile mobs, Raptor performs a forward pounce, Trike damages hostile mobs in a forward charge area, and Rex roars to apply Slowness and Weakness. Basic attacks and abilities consume survivor Stamina and have per-species configurable balance values and cooldowns.\n- This remains a prototype using vanilla entity stand-ins. Live Paper testing is required; Bedrock input behavior also needs Geyser/Floodgate verification.

### Breeding prototype (feature branch)\n- Creatures have persistent Male/Female metadata, displayed in Nearby Taming and creature detail.\n- Sneak + right-click one of your owned creatures to search for a compatible same-species partner within the configured radius. Both parents must be conscious, owned by the same player, opposite sex, and off cooldown.\n- A successful pair creates a single tagged Fertilized Egg item with species, parent UUIDs, parent levels, and owner metadata. Both parents receive a persistent configurable cooldown.\n- Default prototype settings: 6-block partner radius and 24-hour cooldown. These are MinecraftARK defaults, not official ARK values.\n- The egg incubates in the owner's inventory near a placed Egg Incubator and under configured ambient/light conditions. Progress persists in item metadata and pauses when conditions are unsuitable. A Wyvern Nest can produce Fire/Lightning/Poison/Ice Wyvern eggs on a cooldown. Hatched Wyverns become owned and can be ridden bareback. Wyvern elemental breath and genetic/imprinting systems are simplified prototypes; full ARK thermal simulation, nest ecology, baby care, and advanced genetics remain outstanding.\n\n### Breeding, incubation, growth and imprinting prototype
- Sneak + right-click an owned creature to breed it with a nearby same-species, opposite-sex creature owned by the same player. Both parents must be alive, conscious, unmounted, and off cooldown.
- The fertilized egg stores species, parent UUIDs, parent levels, owner, and mutation metadata. Both parents receive a persistent cooldown.
- Keep the egg in its owner's inventory while online and within eight blocks of a placed Egg Incubator (a tagged barrel). The incubator is an Engram-unlocked craftable item. Default incubation is five minutes of suitable conditions; progress persists in egg metadata. The first-pass thermal gate derives a configurable ambient index from combined light, weather, and world time (default index 0.25–1.0; light 8–15). Storms and nighttime lower the index. Progress pauses outside either configured range. This is a simple Minecraft environment proxy, not ARK's temperature simulation. On completion, an owned offspring spawns near the owner at the rounded average parent level, capped by the species maximum.
- Offspring use a configurable juvenile-to-adult scale/name progression (default 30 minutes). The scale effect depends on the stand-in entity supporting the Paper `SCALE` attribute.
- The owner can right-click a juvenile with an empty hand to gain imprint progress (default 20% every five minutes). Full imprint applies a 10% max-health and attack-damage bonus where those attributes are supported.
- Mutation prototype: parents can pass on their recorded Health or Damage trait. Each breeding attempt has a configurable 2.5% chance to add one new trait, capped by a configurable combined lineage count (default 20). A new trait adds 10% to the corresponding supported attribute on the offspring.
- These are MinecraftARK prototypes. Dedicated incubation structures, ARK-style baby care, advanced multi-stat genetics, and live-server verification remain outstanding.

### Experimental taming prototype (feature branch)
The `feature/ark-taming-foundation` branch adds an initial knockout/taming slice for configured creature stand-ins:
- Damage adds prototype torpor; torpor drains over time.
- At the prototype knockout threshold, the creature is immobilized.
- Feed a knocked-out creature its configured species food item to increase taming progress; sweet berries are the fallback when no preference is configured.
- At 100%, the tamer UUID is stored on the creature as a prototype ownership marker.
- If torpor drains below the threshold before taming completes, the creature wakes up.

These are temporary MinecraftARK prototype rules, not official ARK balance. Sweet berries remain a fallback only when no species food preference is configured. Narcotics and configurable species-specific food preferences are now present on the feature branch. The effectiveness value is a configurable prototype indicator only; bonus levels and official ARK effectiveness calculations are not implemented. Interactive detail controls support preferred food, Narcotic, status refresh, and owner-only Follow / Stay. Edge-case hardening now enforces a true 16-block radius in both the list and action methods, and checks that the player is online and alive. Live Paper testing remains outstanding. Owner-controlled Follow / Stay commands are implemented on this branch. The current branch has passed CI, but must still be tested on a disposable Paper server before production use.

## Commands

| Command | Access |
|---|---|
| `/mark help`, `version`, `menu`, `stats`, `hud`, `follow`, `stay` | Everyone |
| `/mark upgrade <stat>`, `engrams`, `learn <id>`, `recipes`, `craft <id>` | Everyone |
| `/mark spawn <creature> [level]` | `minecraftark.spawn` (operator by default) |
| `/mark inventory` | Everyone; opens nearest owned creature storage within 16 blocks |\n| `/mark stats <player>` | `minecraftark.admin` |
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
- [ ] Live test knockout/taming, torpor, narcotics, food preferences, and Follow / Stay behavior
- [ ] Live-test saddle crafting, equip, owner checks, mount and dismount
- [ ] Live-test mounted steering, stamina drain, exhaustion and regeneration after dismount
- [ ] Live-test basic mounted attacks and Parasaur scan, Raptor pounce, Trike charge, and Rex roar\n- [ ] Live-test mounted Hide and Raw Meat harvesting\n- [ ] Expand creature-specific resource harvesting and attacks
- [x] Initial egg incubation, breeding, imprinting, and mutation prototypes
- [ ] Full ARK egg temperature, nest ecology, baby care, and advanced genetics
- [ ] ARK-accurate engram progression and verified recipe data
- [ ] Crafting stations, tribes, supply drops, caves, artifacts, and bosses
- [ ] Java/Bedrock compatibility testing


### Taming prototype additions
- A custom Narcotic item can be crafted at a Cauldron after unlocking the Narcotics engram (prototype recipe: five Narcoberries and one Spoiled Meat).
- Right-click a wild configured creature with Narcotic to add torpor; the prototype currently adds 20 torpor per item.
- Creatures accept the custom food item IDs configured for their species in `config.yml`; each accepted item adds the configured taming progress. Sweet Berries are only the fallback when a creature has no food preference configured.
- These values and recipes are temporary MinecraftARK balance, not official ARK values. The effectiveness indicator is a configurable prototype, not an official ARK calculation. Interactive taming controls and owner-only movement controls are now implemented as a feature-branch prototype. Full live-server validation remains outstanding.


### Rock Drake and Managarmr prototype

- Rock Drake is registered as a non-knockout-tameable creature and is raised from a custom Rock Drake Egg. A player-crafted Rock Drake Nest produces the egg on a configurable cooldown; the egg uses the existing Egg Incubator workflow and hatches into an owned Rock Drake.
- Rock Drake has a species saddle, a forward glide/dash-style launch, and a short camouflage effect. Wall and ceiling climbing are not implemented yet.
- Managarmr is registered as a knockout-tameable creature with a configured raw-meat food preference. It has a species saddle, a forward ice attack that damages and heavily slows wild targets, and a movement burst.
- These are gameplay prototypes using a PHANTOM stand-in for Rock Drake and a POLAR_BEAR stand-in for Managarmr. They do not yet have ARK models, textures, sounds, or animations. All balance values are MinecraftARK defaults, not official ARK values.

### Expanded dinosaur roster

- Added Spinosaurus, Stegosaurus, Ankylosaurus, and Doedicurus with configurable creature definitions, knockout taming food preferences, species saddles, Engrams, and crafting recipes.
- Mounted special attacks: Spinosaurus forward surge, Stegosaurus tail sweep, Ankylosaurus ground slam, and Doedicurus rolling bash. These are MinecraftARK approximations using vanilla entity stand-ins, not exact ARK animations or balance.

### Large and utility dinosaur additions

- Added Brontosaurus, Giganotosaurus, and Therizinosaurus with configurable taming preferences, saddles, Engrams, and recipes.
- Mounted special attacks use prototype approximations: Brontosaurus tail stomp, Giganotosaurus rage bite, and Therizinosaurus claw swipe. Creature models and animations remain part of the planned resource pack.

### Mounted resource harvesting

- Mounted owners receive additional species-specific resources when breaking natural blocks: Ankylosaurus specializes in metal-bearing and stone blocks, Doedicurus in stone, Stegosaurus in plant fiber, Therizinosaurus in wood and fiber, and Brontosaurus in thatch.
- Player-placed gatherable blocks do not receive these bonuses. The bonus system supplements normal MinecraftARK resource drops and is an initial ARK-inspired harvesting pass.

### Flyer prototype

- Added Pteranodon and Argentavis with saddles, Engrams, recipes, and configurable taming preferences.
- Mounted flight uses forward/back movement and the rider's look direction to climb or dive; jump adds lift. Pteranodon has a barrel-roll dash prototype and Argentavis has a dive attack. Both currently use PHANTOM stand-ins and need live server and Bedrock input testing.

### Species-specific egg incubation

- Egg incubation now supports per-species thermal-index and light ranges. Classic Fire, Lightning, and Poison Wyvern eggs use warmer/brighter conditions; Ice Wyvern has a separate range; Rock Drake eggs require a colder/darker environment proxy.
- This is still a configurable Minecraft light/weather/time approximation, not a true temperature simulation or ARK's full incubation system.

### Future Java and Bedrock visual-pack architecture

- The final visual delivery will require separate Java Edition and Bedrock Edition packs. Geyser does not convert Java resource packs into Bedrock packs, so the Bedrock pack and its item/entity mappings must be authored separately.
- A Java resource pack can replace textures, item models, sounds, and UI, but custom creature geometry needs a compatible model-rendering layer or a display-entity implementation. For Bedrock custom creatures, Geyser's custom entity API and a Bedrock pack are possible routes; the current Geyser custom-entity API is experimental in the 26.2 generation. These compatibility choices will be validated before the visual milestone begins.


## Mounted encumbrance
- Mounted movement now checks the creature's stored cargo weight. By default, speed begins decreasing above 50% capacity and reaches a maximum 40% reduction at full capacity.
- Configure `riding.encumbrance.start-ratio` and `riding.encumbrance.maximum-speed-penalty` in `config.yml`. These are MinecraftARK prototype values, not official ARK balance.


## Creature storage safety
- Only one player can open a given creature's storage at a time, preventing concurrent sessions from overwriting one another.
- Storage is checked again when the menu closes; over-capacity changes are discarded before saving. This still needs live Paper testing.


## Tribe system foundation
- Added persistent tribe records in `tribes.yml`, including tribe name, leader UUID, and member UUIDs.
- Players can use `/mark tribe create <name>`, `/mark tribe invite <player>`, `/mark tribe accept`, `/mark tribe leave`, `/mark tribe info`, and `/mark tribe kick <player>`.
- Tribe names are limited to 3-16 letters, numbers, or underscores. Invitations are stored across restarts and expire after 24 hours. Invitations and removals currently require the target player to be online.
- Only the tribe leader can invite or remove members. A leader can disband the tribe by leaving when they are its only member. Members of the same tribe can use one another's tamed creatures, including mounting, mounted attacks/abilities, follow/stay controls, and creature storage; the original tamer remains the recorded owner.


### Tribe leadership and capacity
- Tribe size defaults to eight members and can be changed with `tribes.max-members` in `config.yml`.
- Added `/mark tribe transfer <player>` to transfer leadership to an existing online tribe member and `/mark tribe disband` for the current leader to disband the tribe and clear its invitations.

- Added `/mark tribe chat <message>` for private chat delivered only to online members of the sender's tribe.


## Supply drop prototype
- Added timed supply crates that spawn on safe surface locations 48-96 blocks from a randomly selected online player by default. Each crate contains 4-7 rolls of configurable custom-item loot, broadcasts its coordinates, and expires after 30 minutes by default.
- Active crate locations and expiry timestamps are saved in `supply-drops.yml`. Spawn interval, search radius, lifetime, enable switch, and loot IDs are configurable under `supply-drops` in `config.yml`. This is a first-pass chest-based prototype, not the official ARK beacon/loot-tier system.

- Server operators can use `/mark drop` to trigger an immediate test supply crate (requires the existing admin/debug permission).


## Cave artifacts and boss encounters
- Added ten unique artifact items, placeable Cave Artifact Cache barrels, and a craftable Boss Summoning Altar.
- A cache yields one random configured artifact and persists its cooldown in the barrel's block data. Caches are player-placed prototypes; caves, cache placement, cave creatures, and natural artifact spawning are not generated automatically.
- The altar selects the highest tier for which the player carries the required artifact set: Gamma (3), Beta (6), or Alpha (10). It consumes the set only after the configured boss creature successfully spawns, persists an altar cooldown, and prevents a second active MinecraftARK boss in the same world.
- Boss encounters have a configurable timeout and reward rolls/XP. Current boss entities are the configured vanilla Ender Dragon stand-ins, not custom ARK boss models or scripted multi-phase boss AI.
- Configure `cave-artifacts` and `bosses.tiers` in `config.yml`. Values are MinecraftARK prototype balance, not official ARK requirements or rewards.

- Natural cache spawning now periodically checks for online players underground in dark Overworld caves, then attempts to place a cache on a natural stone floor nearby. Spawn interval, player Y limit, radius, and vertical search range are configurable. This is runtime cave placement, not a custom cave generator or guaranteed spawn.

### Passive taming prototype (feature branch)

- Equus uses the custom `rockarrot` item; Mantis uses `deathworm_horn`.
- Feed the configured custom item by right-clicking a wild, conscious creature. A per-creature cooldown prevents rapid feeding; progress and ownership are saved on the entity.
- The Nearby Taming detail page can also feed one preferred item from the player's inventory.
- These are first-pass MinecraftARK interactions, not official ARK food effectiveness or timing values. The items currently use carrot and bone stand-ins; natural harvesting and custom models are not implemented.
- Test on a disposable Paper server: `/mark spawn equus 1`, then `/mark give <player> rockarrot 10`; hold Rockarrot and right-click the Equus, waiting for the configured cooldown between feeds. Repeat with `mantis` and `deathworm_horn`.
- Live Paper and Geyser/Bedrock verification is still required.

### Juvenile raising

- Hatched creatures begin at 60% scale and grow over the configured `breeding.growth-seconds`.
- Juveniles only accumulate growth while their food timer is active. They receive a short initial food reserve at hatch.
- Their owner can right-click a juvenile while holding a configured custom food item. The default food timer extension is five minutes per feed.
- Configure diets under `breeding.juvenile-foods`; the default accepts Raw Meat or Narcoberry, with species overrides for selected carnivores and herbivores.
- If the food timer expires, growth pauses and the juvenile name displays `needs food`. It does not currently starve or die.
- This is a gameplay foundation. Full ARK baby care, species-specific maturation rates, cuddle requests, and imprint multipliers remain planned.

### ARK-specific juvenile food

- Wyvern-line juveniles (including Crystal Wyverns and Voidwyrm) require the custom `wyvern_milk` item by default.
- Rock Drake juveniles require `nameless_venom`.
- Alpha Fire Wyvern and Alpha Blood Crystal Wyvern deaths drop a small prototype amount of Wyvern Milk. Nameless deaths drop Nameless Venom.
- These are configurable gameplay drops and prototype quantities. The custom items currently use vanilla material stand-ins; custom models and full ARK acquisition rules are part of later balancing and resource-pack work.
