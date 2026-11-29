# MinecraftARK development status

## Verified branch and CI state
- Active development branch: `feature/ark-taming-foundation`.
- Pull Request #5 was merged into `main`; subsequent taming and creature-control work remains on this feature branch.
- Builds #56–#71 completed successfully. Java 25 setup, Gradle build, and MinecraftARK JAR artifact upload passed in each run. Saddle/mount code build #71 passed.
- Build #46 failed because the first Nearby Taming page used an invalid material constant. Build #47 corrected it and passed. Build #57 also passed after the effectiveness indicator was added.
- Interactive taming detail UI and inventory actions are committed. Edge-case hardening in Builds #66 and #67 passed CI. Build #68 checks the true 16-block Nearby Taming radius; Build #69 checks this status-document update.
- CI success verifies compilation and artifact packaging only. No live Paper server test has yet been confirmed.

## Implemented in source
- YAML-backed player profiles, XP and leveling, nine survivor stats, survival values, weight effects, and action-bar HUD.
- Custom items, resource gathering, configurable recipes, and engram unlock rules.
- Inventory menu with Survivor Stats, Engrams, Crafting, Creature Catalogue, Nearby Taming, and a creature detail page.
- Configured creature stand-ins for Dodo, Parasaur, Raptor, Trike, and Rex, using vanilla Minecraft entity types.
- Creature ID, level, and spawn attribution stored in entity persistent data. Chunk unload and restart behavior still needs live testing.
- Experimental taming foundation: torpor, knockout, torpor drain, configured food progress, and owner UUID at completion.
- Custom Narcotic item and prototype recipe, plus configurable species-specific food preferences.
- Nearby Taming list shows level, state, torpor, progress, effectiveness, and health. Selecting a creature opens a detail page.
- Detail page actions: feed one preferred food item from player inventory to an unconscious wild creature; apply one Narcotic to a conscious wild creature; refresh status; and toggle Follow / Stay for a creature owned by the clicking player.
- Inventory actions identify the target by entity UUID and re-check entity validity, world, distance, and ownership before acting. The Nearby Taming list, detail page, and action methods now consistently enforce a 16-block radius; action methods also reject dead or offline players.
- Taming-effectiveness prototype starts at 100% and decreases by the configured amount after each accepted feed. This is not the official ARK formula and does not calculate bonus levels.
- Tamed-creature protection against direct damage and interaction by non-owners.
- Owner-controlled `/mark follow` and `/mark stay` commands.

## Known limitations and testing still required
- Creatures are vanilla entity stand-ins, not custom dinosaur models or full ARK creature AI.
- Knockout, torpor, narcotic strength, taming food, progress, and effectiveness are MinecraftARK prototype values, not verified official ARK balance.
- Follow movement, menu actions, food consumption, and taming completion have not been verified on a live Paper server.
- Entity persistence across chunk unload, restart, and plugin reload needs live testing.
- Geyser/Floodgate compatibility has not been confirmed on the target crossplay server.
- Species saddle item definitions, saddle Engrams and recipes, Hide harvesting, saddle equip, and basic passenger mounting are now implemented on the feature branch. Builds #72–#75 are checking integration; final outcomes must be confirmed.
- Mount steering, riding stamina, mounted attacks/harvesting, and species-specific mount abilities remain future work.
- Eggs, incubation, breeding, imprinting, mutations, tribes, supply drops, caves, artifacts, and bosses remain future work.

## Next milestones
1. Finish CI verification for the 16-block list filter and updated documentation.
2. Live-test knockout, torpor, Narcotics, preferred food, taming completion, owner controls, and Follow / Stay on a disposable Paper 26.2 server with Java 25.
3. Verify saddle item/Engram/recipe loading and animal Hide harvesting in CI.
4. Live-test saddle crafting, owner-only equip, mounting, and dismounting on Paper 26.2 / Java 25.
5. Implement steering and riding-specific creature controls after the basic mount loop is stable.
6. Continue breeding, eggs, incubation, imprinting, and mutations.
7. Verify ARK-specific recipes, engram costs, progression, and creature data against reliable references before calling them ARK-accurate.

## Saddle and riding prototype
- Custom saddles exist for Parasaur, Raptor, Trike, and Rex; Dodo is intentionally not saddled in this milestone.
- The matching saddle must be in the owner's hand to equip it on their tamed creature. Empty-hand right-click mounts; sneak dismounts.
- Hide is awarded in small amounts when a player harvests an animal in Survival mode, making the current saddle recipes craftable through normal play.
- This is a basic passenger mount only. Steering, stamina, attacks, harvesting, and special abilities are not implemented. Bedrock inventory/interact behavior still needs Geyser/Floodgate testing.

## Accuracy note
All current balance values are MinecraftARK prototype values unless explicitly verified against ARK: Survival Evolved.