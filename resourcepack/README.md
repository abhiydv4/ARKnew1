# MinecraftARK Resource Pack

This pack is generated from the real item definitions in `src/main/resources/items.yml`.

## Reference and art direction
The visual reference is **ARK: Survival Evolved (ASE)**: grounded survival materials, rugged crafted equipment, recognizable resource silhouettes, colored crystals, eggs, cave artifacts, industrial stations, and a distinct Tek endgame palette. All generated icon artwork is original. No extracted ARK game textures, meshes, or proprietary assets are included.

## Generate
Run `python3 resourcepack/generate.py` from the repository root. It reads the plugin's item catalogue, generates the item model definitions and original 64x64 icons, then creates `MinecraftARK-ResourcePack.zip`.

Target: Minecraft Java 26.2, resource pack format 88.

The plugin assigns each custom item the matching `minecraftark:<item_id>` item model. The pack changes item icons only. Creature geometry, animations, structures, and the complete ARK inventory screen require separate model/UI systems and are not claimed by this pack.
