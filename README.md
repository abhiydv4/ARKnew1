# MinecraftARK 0.1.0
ARK-inspired survival for Paper 1.21.4, Java 21. Developer: Abhishekydv.

**Not yet compiled against Paper or run on a server.** See DEVELOPMENT_STATUS.md.
All gameplay numbers and recipes are custom, not official ARK values.

## Build
- Locally (JDK 21, internet): `./gradlew clean build` (Windows: `gradlew.bat clean build`).
  Output: `build/libs/MinecraftARK.jar`.
- GitHub: put these files at the repository root, including the hidden `.github` folder.
  Open Actions > Build (use "Run workflow" if no run started). After a successful run, download the
  MinecraftARK artifact. A failed Gradle build uploads a build-log artifact.

## Install
Test on a copy of your server first. Put the JAR in `plugins/` and start the server.
Config and player data are in `plugins/MinecraftARK/`.

## Commands
| Command | Permission |
|---|---|
| /mark help, version, stats, hud | everyone |
| /mark upgrade <stat>, engrams, learn <id>, recipes, craft <id> | everyone |
| /mark stats <player> | minecraftark.admin |
| /mark reload | minecraftark.reload |
| /mark give <player> <item> [amount] | minecraftark.give |
| /mark level <player> <level>, xp <player> <amount> | minecraftark.level |
| /mark setstat <player> <stat> <points> | minecraftark.admin |
| /mark debug | minecraftark.debug |

`minecraftark.admin` includes all the others. `level` does not grant or remove points.

## Playing
- Gather logs, stone, grass, iron ore, quartz ore and obsidian in survival for ARK resources and XP.
- To drink: sneak with an empty hand and right-click a block while aiming through water at it.
- Crafting is command-based and needs the learned engram and any listed station block nearby.

## Configuration
config.yml (gathering XP, vanilla weight), stats.yml, leveling.yml, survival.yml, hud.yml,
items.yml, resources.yml, recipes.yml, engrams.yml, messages.yml.
`/mark reload` validates them; if loading fails, the old settings stay and the console shows why.
Some command listing text is in code, not messages.yml.

## Velocity, Geyser, LuckPerms
No special integration. Standard permissions should work with LuckPerms, and the interface uses
chat and the action bar. None of this is tested. Player data is per backend server, not synced.
