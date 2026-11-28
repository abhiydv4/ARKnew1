# Status

## Build and test
- Pure game rules (leveling, stat allocation, engram unlocks, weight): 19 checks passed.
- The same tests ran through build.gradle with Paper code and dependency removed.
- Bundled YAML files parse.
- Full plugin build: NOT DONE (Paper repository and Gradle download unreachable).
  Server code is not compile-checked, so compile errors are possible. No JAR exists.
- GitHub Actions workflow: NOT RUN. Checked locally for YAML syntax and matching paths only.
- Live server test: NOT DONE.

## Implemented in source, unverified on Paper
Saved player profiles, XP/levels (cap 105), 9 stats, water, stamina, weight slowdown,
action-bar HUD, 12 custom items, gathering, 3 engrams and 3 timed recipes, /mark commands.

## Partial
- Food only slows vanilla hunger; starvation and regeneration are vanilla.
- Oxygen sets maximum air. Stamina affects sprinting and speed only.
- Overload stops walking, not jumping or vehicles.
- Station checks happen when a craft starts. Jobs are cancelled and refunded on quit or reload.
- HUD supports on/off per player only.

## Not implemented
Creatures, spawning, AI, taming, torpor, breeding, eggs, mutations, imprinting, structures,
bosses, artifacts, caves, Ascension, SQLite, Smithy/Fabricator/Cooking Pot/Industrial Forge,
/mark creature and /mark spawn, creatures.yml and taming.yml. No ARK research was done.

## Known risks
- Custom items are blocked in common vanilla uses (crafting, smelting, anvil, smithing,
  placing, eating), not every one (e.g. trading, brewing, composting, Crafter block).
- Crash can lose up to 5 minutes of ARK progress, which may differ from vanilla inventory saves.
- Removing the plugin leaves players' raised maximum health in vanilla data.
- Hide has no gathering source yet.

## Fixed during review
Restart no longer resets maximum health; reload refunds active crafts first.

## Next
1. Run the full build and fix any errors. 2. Test on a Paper 1.21.4 server. 3. Creatures and taming.

## Changelog
0.1.0: first source release (see Implemented).
