# MinecraftARK development status

## Verified build state
- Pull Request #3 was merged into `main` on 2026-11-29.
- GitHub Actions Build #24 on `main` completed successfully after the merge.
- Build #22 and Build #23 also completed successfully on `feature/ark-style-ui`.
- A successful CI build confirms compilation and artifact packaging. It does not confirm live-server behavior.
- Live Paper server testing has not yet been reported.

## Implemented in source
- Player profiles stored as YAML, XP and leveling, nine survivor stats, water, stamina, weight effects, and action-bar HUD.
- Custom items, resource gathering, configurable recipes, and engram unlock rules.
- Inventory-based ARK-inspired menu: Survivor Stats, Engrams, Crafting, and Creature Catalogue.
- Creature definitions loaded from `creatures.yml`.
- Admin creature spawning using configured vanilla entity stand-ins, with custom name, level, and health scaling.
- Creature spawn metadata stored in entity PersistentDataContainer. Spawned creatures are marked persistent and configured not to despawn from distance where the entity type supports that behavior.

## Creature limitations
- Dodo, Parasaur, Raptor, Trike, and Rex are currently vanilla Minecraft entity stand-ins.
- There are no custom dinosaur models or ARK-specific creature AI yet.
- Experimental knockout/taming foundation exists on `feature/ark-taming-foundation`: damage builds torpor, torpor drains, knockout immobilizes the creature, sweet berries add taming progress, and the tamer UUID is stored at 100%.\n- The taming prototype uses temporary project balance and sweet berries as a placeholder. Narcotics, species food preferences, taming effectiveness, dedicated taming UI, follow/command behavior, saddles, riding, breeding, eggs, imprinting, and mutations remain unimplemented.
- Persistence metadata is written to the entity. World-save/restart behavior still needs live Paper testing.

## Other known partial systems
- Food currently interacts with vanilla hunger rather than a complete ARK food system.
- Oxygen, stamina, and overweight effects are simplified.
- Crafting station checks happen when a craft starts.
- The inventory menu is a Minecraft GUI, not ARK's original 3D interface.
- Geyser/Floodgate compatibility has not been confirmed on a live crossplay server.

## Next milestones
1. Verify creature persistence, metadata, spawn permissions, and despawn behavior on a disposable Paper 26.2 server.
2. Implement knockout taming with torpor, food preferences, and taming progress.
3. Add saddles and riding after taming is stable.
4. Continue breeding, eggs, imprinting, and mutations.

## Research note
Do not label recipes, engram costs, levels, or creature statistics as ARK-accurate until verified against reliable ARK: Survival Evolved references. Project balance values must be identified as MinecraftARK values.
