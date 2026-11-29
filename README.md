# MinecraftARK 0.1.0

ARK-inspired survival plugin for Paper **26.2**, targeting **Java 25**.
Developer: Abhishekydv.

> Development status: this is an early playable-foundation project, not an 80% ARK recreation yet. The current code includes player stats, leveling/XP, engram unlocks, weight rules, survival values, resource gathering, configurable items/recipes, and a HUD. Creature spawning, taming, saddles, breeding, imprinting, tribes, bosses, and ARK map progression are not implemented yet. Do not describe or use this build as a complete ARK replacement.

## Build

Requirements: JDK 25 and internet access.

```bash
./gradlew clean build
```

Output: `build/libs/MinecraftARK.jar`.

GitHub Actions workflow: `.github/workflows/build.yml`. Open the repository's Actions tab and inspect the latest **MinecraftARK Build** run. Download the `MinecraftARK` artifact only after the run succeeds. A failed build uploads a `build-log` artifact.

## Install and test

Use a disposable test server running Paper 26.2 with Java 25. Back up the server first. Put the JAR in `plugins/`, start the server, and inspect the console for errors. This project must be tested on a real server before production use.

## Commands

| Command | Permission |
|---|---|
| `/mark help`, `version`, `stats`, `hud` | everyone |
| `/mark upgrade <stat>`, `engrams`, `learn <id>`, `recipes`, `craft <id>` | everyone |
| `/mark stats <player>` | `minecraftark.admin` |
| `/mark reload` | `minecraftark.reload` |
| `/mark give <player> <item> [amount]` | `minecraftark.give` |
| `/mark level <player> <level>`, `xp <player> <amount>` | `minecraftark.level` |
| `/mark setstat <player> <stat> <points>` | `minecraftark.admin` |
| `/mark debug` | `minecraftark.debug` |

## Configuration

The plugin creates YAML files for stats, leveling, survival, HUD, items, resources, recipes, engrams, and messages. Recipe and balance values are currently custom MinecraftARK values, not verified official ARK: Survival Evolved values.

## Crossplay

The plugin is designed around server-side Paper mechanics, so Bedrock users can potentially participate through Geyser and Floodgate without installing Java mods. Geyser/Floodgate compatibility with the exact Paper 26.2 server and Bedrock client versions must be checked separately. Crossplay has not yet been verified for this project.

## Roadmap still outstanding

- Creature definitions, spawning, stats, and persistence
- Passive and knockout taming, food preferences, torpor, and saddles
- Eggs, incubation, breeding, imprinting, and mutations
- ARK-accurate engram levels/points and recipe data
- Crafting stations, tribe systems, drops, caves, artifacts, and bosses
- Java/Bedrock gameplay and server compatibility testing
