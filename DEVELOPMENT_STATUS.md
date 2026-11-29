# MinecraftARK development status

## Verified branch and CI state
- Active development branch: `feature/ark-taming-foundation`.
- Pull Request #5 was merged into `main`; the later taming and creature-control work described below remains on the feature branch.
- Builds #56, #57, #58, and #59 all completed successfully on the feature branch.
- Each of Builds #56–#59 passed Java 25 setup, Gradle compilation, and MinecraftARK JAR artifact upload.
- Build #46 failed because the first Nearby Taming inventory page used an invalid material constant. Build #47 corrected the material and passed. Later UI updates, including Build #57, also passed.
- CI success verifies compilation and artifact packaging only. No live Paper server test has yet been confirmed.

## Implemented in source
- YAML-backed player profiles, XP and leveling, nine survivor stats, survival values, weight effects, and action-bar HUD.
- Custom items, resource gathering, configurable recipes, and engram unlock rules.
- Inventory-based menu with Survivor Stats, Engrams, Crafting, Creature Catalogue, and Nearby Taming pages.
- Configured creature stand-ins for Dodo, Parasaur, Raptor, Trike, and Rex, using vanilla Minecraft entity types.
- Creature ID, level, and spawn attribution stored in entity persistent data. Spawned entities are marked persistent; actual chunk unload and restart behavior still needs live testing.
- Experimental taming foundation: damage adds torpor, torpor drains over time, knockout immobilizes a creature, configured food increases taming progress, and the tamer UUID is stored when progress reaches 100%.
- Custom Narcotic item and prototype recipe, plus configurable species-specific food preferences.
- Nearby Taming page displays creature level, state, torpor, taming progress, taming-effectiveness indicator, and health. This page is currently read-only.
- Taming-effectiveness prototype starts at 100% and decreases by the configured amount after each accepted feed. It is not the official ARK formula and does not yet calculate bonus levels.
- Tamed-creature protection against direct damage and interaction by non-owners.
- Owner-controlled `/mark follow` and `/mark stay` commands for the nearest owned creature within 16 blocks.

## Known limitations and testing still required
- Creatures are vanilla entity stand-ins, not custom dinosaur models or full ARK creature AI.
- Knockout, torpor, taming food, narcotic strength, progress, and effectiveness are project prototype values, not verified official ARK balance.
- Nearby Taming is a read-only status page; interactive inventory controls are not implemented yet.
- Follow movement and Stay behavior have compiled but have not been verified in live gameplay.
- Entity metadata persistence across chunk unload, server restart, and plugin reload has not been verified on a live Paper server.
- Geyser/Floodgate compatibility has not been confirmed on the target crossplay server.
- Saddles, riding, eggs, incubation, breeding, imprinting, mutations, tribes, supply drops, caves, artifacts, and bosses remain future work.

## Next milestones
1. Add interactive, owner-checked taming controls to the Nearby Taming inventory UI.
2. Verify taming, torpor, narcotics, food consumption, Follow/Stay, and creature persistence on a disposable Paper 26.2 server with Java 25.
3. Implement saddles and riding after the taming and creature-control loop is stable.
4. Continue breeding, eggs, incubation, imprinting, and mutations.
5. Verify ARK-specific recipes, engram costs, progression, and creature data against reliable ARK references before describing them as accurate.

## Accuracy note
All current balance values are MinecraftARK prototype values unless a feature is explicitly identified as verified against ARK: Survival Evolved.