# MinecraftARK development status

## Verified branch and CI state
- Active development branch: `feature/ark-taming-foundation`.
- Pull Request #5 was merged into `main`; subsequent taming and creature-control work remains on this feature branch.
- Builds #56–#88 completed successfully. Java 25 setup, Gradle build, and MinecraftARK JAR artifact upload passed. Builds #78–#79 passed for rider input steering and scheduling; Builds #80–#82 passed for stamina drain, mounted regeneration handling, and riding configuration; Builds #86–#88 passed for per-species speeds and documentation.
- Build #46 failed because the first Nearby Taming page used an invalid material constant. Build #47 corrected it and passed. Build #57 also passed after the effectiveness indicator was added.
- Interactive taming detail UI and inventory actions are committed. Edge-case hardening in Builds #66 and #67 passed CI. Build #68 checks the true 16-block Nearby Taming radius; Build #69 checks this status-document update.
- CI success verifies compilation and artifact packaging only. No live Paper server test has yet been confirmed.

## Implemented in source
- YAML-backed player profiles, XP and leveling, nine survivor stats, survival values, weight effects, and action-bar HUD.
- Custom items, resource gathering, configurable recipes, and engram unlock rules.
- Inventory menu with Survivor Stats, Engrams, Crafting, Creature Catalogue, Nearby Taming, and a creature detail page. The Creature Catalogue now documents saddle, basic attack, and special ability controls.
- Mounted Wyvern breath prototype: Fire/Ember/Corrupted variants ignite targets; Lightning weakens/slows; Poison/Blood apply poison; Ice/Water slow; Voidwyrm applies levitation. These effects are MinecraftARK approximations, not official ARK attack behavior.
- A craftable Wyvern Nest is a tagged barrel structure. Right-click it to collect one random configured Fire/Lightning/Poison/Ice Wyvern egg; the default nest cooldown is 60 minutes and persists in the barrel's data.
- Configured creature stand-ins for Dodo, Parasaur, Raptor, Trike, and Rex, plus Fire/Lightning/Poison/Ice Wyverns, Tropical/Blood/Ember Crystal Wyverns, Water/Forest/Corrupted/Brute/Alpha/Bone/Zombie Wyvern variants, Voidwyrm, Dodo Wyvern, Crystal Wyvern Queen, and the Dragon boss. Wyverns use PHANTOM stand-ins; the boss uses ENDER_DRAGON. These are not custom ARK models.
- Creature ID, level, spawn attribution, and Male/Female sex stored in entity persistent data. Older creatures receive sex metadata the first time it is displayed. Chunk unload and restart behavior still needs live testing.
- Experimental taming foundation: torpor, knockout, torpor drain, configured food progress, and owner UUID at completion.
- Custom Narcotic item and prototype recipe, plus configurable species-specific food preferences.
- Nearby Taming list shows level, state, torpor, progress, effectiveness, and health. Selecting a creature opens a detail page.
- Detail page actions: feed one preferred food item from player inventory to an unconscious wild creature; apply one Narcotic to a conscious wild creature; refresh status; and toggle Follow / Stay for a creature owned by the clicking player.
- Inventory actions identify the target by entity UUID and re-check entity validity, world, distance, and ownership before acting. The Nearby Taming list, detail page, and action methods now consistently enforce a 16-block radius; action methods also reject dead or offline players.
- Taming-effectiveness prototype starts at 100% and decreases by the configured amount after each accepted feed. This is not the official ARK formula and does not calculate bonus levels.
- Tamed-creature protection against direct damage and interaction by non-owners.
- Owner-controlled `/mark follow` and `/mark stay` commands.\n- Mounted creature combat prototype: a normal swing attacks hostile mobs, animals, and wild MinecraftARK creatures in front of the mount (but not tamed ARK creatures); sneak + swing activates the species ability. Parasaur scans for nearby hostile mobs; Raptor pounces forward; Trike charges and damages hostile mobs in front; Rex roars and applies Slowness and Weakness. Basic attacks and special abilities consume survivor Stamina and use per-species configurable values and cooldowns.

## Known limitations and testing still required
- Creatures are vanilla entity stand-ins, not custom dinosaur models or full ARK creature AI.
- Knockout, torpor, narcotic strength, taming food, progress, and effectiveness are MinecraftARK prototype values, not verified official ARK balance.
- Follow movement, menu actions, food consumption, and taming completion have not been verified on a live Paper server.
- Entity persistence across chunk unload, restart, and plugin reload needs live testing.
- Geyser/Floodgate compatibility has not been confirmed on the target crossplay server.
- Species saddle item definitions, saddle Engrams and recipes, Hide harvesting, saddle equip, and basic passenger mounting are now implemented on the feature branch. Builds #72–#75 are checking integration; final outcomes must be confirmed.
- Mounted directional steering is implemented using Paper player input. Survivor stamina drains while moving a mounted creature, sprinting applies a configurable multiplier, and exhaustion stops horizontal movement and jumping. Passive stamina regeneration is paused while mounted. Walk and sprint speeds can be configured separately for Parasaur, Raptor, Trike, and Rex.
- Mounted basic attacks and species abilities are implemented as an initial prototype but need live Paper testing. Mounted animal harvesting now awards the existing Hide drop plus 1–3 custom Raw Meat when the owner kills an animal while riding their own saddled creature. Broader resource harvesting and expanded attack mechanics remain future work.
- Male/Female metadata is displayed in Nearby Taming and creature detail. Sneak + right-click an owned creature to pair it with a nearby same-species, opposite-sex creature owned by the same player. Both parents must be alive, conscious, unmounted, and off cooldown. A successful pair creates a tagged Fertilized Egg item with species, parent UUIDs, parent levels, and owner metadata; a persistent cooldown is applied to both parents. Keep the egg in its owner's inventory while online and within eight blocks of a placed Egg Incubator (a tagged barrel). The incubator is an Engram-unlocked craftable item. Default incubation is five minutes of suitable conditions; progress persists in egg metadata. A first-pass thermal gate derives an ambient index from combined light, weather, and world time (default index 0.25–1.0; light 8–15) at the owner's position. Storms and nighttime lower the index, and progress pauses outside either configured range. This is a simple Minecraft environment proxy, not ARK temperature simulation. On completion, an owned offspring spawns near the owner at the rounded average parent level, capped by the species maximum. Hatched offspring now receive a persistent birth timestamp and a configurable juvenile-to-adult scale/name progression (default 30 minutes). This visual growth prototype depends on the entity supporting the SCALE attribute. Owners can now imprint juveniles by non-sneaking, empty-hand right-click interactions (default 20% per interaction and a 5-minute per-creature cooldown). At 100%, the offspring receives a 10% max-health and attack-damage bonus where supported. A mutation prototype records Health/Damage traits, can inherit a recorded parent trait, and rolls a configurable chance (default 2.5%) for one new trait per breeding attempt, capped by the combined lineage mutation count (default 20). New mutations add 10% to the corresponding supported attribute. This is a simplified prototype. The Egg Incubator and Wyvern Nest are tagged barrel-based prototypes rather than powered machines or full ARK nest structures. Dedicated temperature control, ARK-style baby care, and deeper multi-stat genetics remain future work.

## Next milestones
1. Finish CI verification for the 16-block list filter and updated documentation.
2. Live-test knockout, torpor, Narcotics, preferred food, taming completion, owner controls, and Follow / Stay on a disposable Paper 26.2 server with Java 25.
3. Verify saddle item/Engram/recipe loading and animal Hide harvesting in CI.
4. Live-test saddle crafting, owner-only equip, mounting, and dismounting on Paper 26.2 / Java 25.
5. Live-test mounted steering, stamina drain, exhaustion, and post-dismount regeneration on Paper 26.2 / Java 25.
6. Live-test mounted basic attacks, animal Hide/Raw Meat drops, and the Parasaur, Raptor, Trike, and Rex abilities; then expand resource harvesting and attack mechanics.
7. Live-test breeding eligibility, cooldown persistence, and fertilized egg metadata. Live-test inventory incubation, hatching, ownership, and juvenile growth. Then implement full ARK-style thermal simulation, natural nest ecology, baby care, and deeper multi-stat genetic inheritance.
8. Live-test creature storage persistence, carry limits, item movement, and entity unload/restart behavior.\n9. Verify ARK-specific recipes, engram costs, progression, and creature data against reliable references before calling them ARK-accurate.

## Saddle and riding prototype
- Custom saddles exist for Parasaur, Raptor, Trike, and Rex; Dodo is intentionally not saddled in this milestone.
- The matching saddle must be in the owner's hand to equip it on their tamed creature. Empty-hand right-click mounts; sneak dismounts.
- Hide is awarded in small amounts when a player harvests an animal in Survival mode, making the current saddle recipes craftable through normal play.
- Mounted input steering now supports forward/back/strafe, sprint speed, and jump for the vanilla entity stand-ins. Riding drains the player's survivor Stamina; sprinting costs more, and exhaustion stops horizontal movement and jumping. Normal stamina regeneration is paused while mounted. Per-species walk and sprint speeds are configurable in `config.yml`.
- Normal swing performs a forward basic attack against hostile mobs and animals. Sneak + swing activates a mounted ability: Parasaur scan, Raptor pounce, Trike charge, or Rex roar. Each requires the owner to be riding their saddled creature; attacks and abilities consume survivor Stamina and use configurable cooldowns.\n- These abilities are an initial prototype using vanilla mob stand-ins. Live Paper testing is still required. Bedrock input and interaction behavior need Geyser/Floodgate testing.

## Accuracy note
All current balance values are MinecraftARK prototype values unless explicitly verified against ARK: Survival Evolved.

## Rock Drake and Managarmr prototype
- Added Rock Drake as a non-knockout-tameable egg-raised creature. A crafted, placeable Rock Drake Nest produces its custom egg on a persistent cooldown; the existing Egg Incubator workflow hatches it into an owned creature.
- Added a Rock Drake saddle, Engram, and recipe. Its mounted ability launches the mount forward and applies a short invisibility/camouflage effect to the mount and rider. True wall/ceiling climbing and full momentum-based gliding remain future work.
- Added Managarmr as a knockout-tameable creature with a raw-meat preference, saddle, Engram, and recipe. Its mounted ability applies a forward-cone frost attack with damage and strong Slowness, followed by a movement burst.
- Current visuals are PHANTOM and POLAR_BEAR stand-ins. Custom ARK creature models, textures, sounds, and animations are reserved for the planned resource pack. All movement, damage, and cooldown values are MinecraftARK prototype balance.

## Expanded dinosaur roster
- Added Spinosaurus, Stegosaurus, Ankylosaurus, and Doedicurus creature definitions, food preferences, species saddles, Engrams, and recipes.
- Added mounted special attack prototypes: Spinosaurus forward surge, Stegosaurus tail sweep, Ankylosaurus ground slam, and Doedicurus rolling bash. These use vanilla entity stand-ins and custom MinecraftARK balance; live gameplay testing is still required.

## Large and utility dinosaur additions
- Added Brontosaurus, Giganotosaurus, and Therizinosaurus definitions, taming food preferences, saddles, Engrams, and crafting recipes.
- Added mounted attack prototypes for Brontosaurus, Giganotosaurus, and Therizinosaurus. These use vanilla stand-ins and MinecraftARK balance values; live server testing remains required.

## Creature storage and carry weight\n- Added `/mark inventory` to open the nearest owned creature's 27-slot storage within 16 blocks.\n- Inventory contents are serialized into the creature's persistent entity data when the menu closes, so they are intended to survive chunk unloads and restarts; this still requires live testing.\n- Species-specific carry capacities are configurable. Custom MinecraftARK item weights and the configured vanilla-item weight are used to enforce the limit; rejected over-capacity clicks/drags restore the last accepted inventory state.\n\n## Mounted resource harvesting
- Added owner-only, saddle-mounted harvesting bonuses for natural blocks: Ankylosaurus yields extra metal/flint/crystal from suitable ore/stone blocks; Doedicurus yields stone; Stegosaurus yields fiber from plants; Therizinosaurus yields wood/fiber; Brontosaurus yields thatch.
- Player-placed gatherable blocks are excluded. This is an initial prototype and needs live Paper gameplay testing.

## Flyer prototype
- Added Pteranodon and Argentavis definitions, saddles, Engrams, recipes, and raw-meat taming preferences.
- Mounted flight controls use rider look direction to climb/dive, forward/back movement, jump lift, and stamina drain. Added Pteranodon barrel-roll dash and Argentavis dive attack prototypes. Both use PHANTOM stand-ins; live Paper and Geyser/Floodgate testing remains outstanding.

## Species-specific egg incubation
- Added per-species incubation environment overrides. Classic Fire, Lightning, and Poison Wyvern eggs use warmer/brighter ranges; Ice Wyvern has a separate range; Rock Drake eggs require a cold/dark ambient proxy.
- The environment remains a configurable light/weather/time index, not ARK's actual thermal simulation. Live incubation testing is required.

## Final visual-pack architecture notes
- Plan separate Java Edition and Bedrock Edition resource packs. Geyser does not convert Java packs to Bedrock packs, so Bedrock assets and mappings must be produced separately.
- Java custom creature geometry needs a model-rendering plugin/API or a display-entity composition; a resource pack by itself does not add arbitrary new Java entity types. Geyser's custom entity API can support Bedrock custom entities but is experimental in the 26.2 generation. Validate the final model pipeline before starting the resource-pack milestone.


## Creature encumbrance update
- Mounted movement now applies a configurable encumbrance penalty based on stored cargo: by default, speed starts falling above 50% capacity and is reduced by up to 40% at full capacity, including configured ground and flying mounts. The Creature Detail menu displays current stored weight versus species capacity. Live Paper and Bedrock testing remains outstanding.


## Creature storage safety update
- Creature storage now prevents simultaneous access sessions for the same creature. The inventory is rechecked at close so over-capacity changes cannot be saved by closing the menu before the next-tick validation. Live Paper testing remains required.


## Tribe system foundation
- Implemented persistent tribe storage in `tribes.yml` with tribe names, leader UUIDs, member UUIDs, and pending invitations.
- Added `/mark tribe create <name>`, `invite <player>`, `accept`, `leave`, `info`, and `kick <player>` commands.
- Tribe names must be 3-16 characters (letters, numbers, underscores). Invitations persist across restarts and expire after 24 hours. Invite targets and kick targets must be online.
- Leader-only invitation/removal permissions are enforced. A leader may disband an empty tribe by leaving. Tribe members can now mount, use mounted attacks/abilities, control follow mode, and open storage for one another's tamed creatures; the original owner UUID remains unchanged. Leadership transfer, ranks, alliances, and live server validation remain outstanding.


### Tribe leadership and capacity update
- Added a configurable member limit (`tribes.max-members`, default 8), leadership transfer to an online member, and leader-only disbanding that clears pending invitations. Live Paper testing remains outstanding.

- Added `/mark tribe chat <message>` for private messaging to online members of the same tribe.


## Supply drop milestone
- Added a scheduled supply-drop manager. It chooses a random online player, searches for a safe surface location within configured distance, and places a tagged chest containing configurable MinecraftARK custom-item loot.
- Active drop coordinates and expiry times persist in `supply-drops.yml`; expired tagged chests are removed. Default interval is 15 minutes, radius 48-96 blocks, lifetime 30 minutes, and 4-7 loot rolls. Live Paper testing is still required. This does not yet reproduce ARK's beacon colors, beams, drop tiers, or supply-crate structures.

- Added admin/debug `/mark drop` command to spawn a test crate immediately for validation.


## Cave artifacts and boss encounter milestone
- Added ten PDC-identified artifact items, a craftable/placeable Cave Artifact Cache, and a craftable/placeable Boss Summoning Altar.
- Caches award one random configured artifact and store their cooldown on the barrel tile state, so the cooldown survives restarts.
- Gamma/Beta/Alpha altar tiers require 3/6/10 configured artifacts respectively. The highest eligible tier is selected automatically; artifacts are consumed only after successful spawn.
- Boss encounters are marked in entity PDC, limited to one active encounter per world, expire after a configurable timeout, and award configurable loot rolls plus survivor XP to the killer.
- This milestone does not generate cave terrain, natural cave loot locations, cave creatures, boss arenas, or custom boss AI/models. All current bosses are vanilla Ender Dragon stand-ins. CI validates compilation/package only; live Paper/Geyser gameplay remains untested.

- Extended cave artifacts with periodic natural cache placement near players exploring dark underground Overworld areas. It searches loaded chunks for a low-light air pocket over a natural stone floor and persists the cache marker/cooldown in barrel data. Spawn interval, Y threshold, radius, and vertical range are configurable. Live world-generation and gameplay behavior remain untested.
