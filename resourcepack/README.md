# MinecraftARK Resource Pack

This pack is generated from the plugin's item catalogue at `src/main/resources/items.yml`.

## ARK: Survival Evolved visual direction

The art direction takes cues from **ARK: Survival Evolved (ASE)**: rugged survival materials, resource chunks, crafted saddles, food and taming supplies, eggs, cave artifacts, industrial stations, and a brighter Tek endgame palette. The icon artwork is procedurally drawn original pixel art. It does not contain extracted ARK textures, meshes, or other proprietary game assets.

## Generate and validate

From the repository root:

```bash
python3 -m pip install Pillow
python3 resourcepack/generate.py
```

The generator:
- Reads all item IDs, names, vanilla material stand-ins, and categories from `items.yml`.
- Rebuilds the `minecraftark` namespace from scratch, removing stale assets for deleted items.
- Creates one modern item definition, one model, and one 64x64 RGBA texture for every configured item.
- Writes `minecraftark_manifest.json` with the complete generated catalogue.
- Validates the model-to-texture references, image dimensions, item coverage, and final ZIP contents.
- Creates `MinecraftARK-ResourcePack.zip` in the repository root.

The GitHub Actions workflow runs this generator and validation whenever the item catalogue or resource-pack sources change. The ZIP is published as a workflow artifact.

## Compatibility

- Minecraft Java Edition 26.2
- Resource pack format 88
- Namespace: `minecraftark`

The plugin assigns each custom item the matching `minecraftark:<item_id>` item model. The pack currently replaces the icons for all configured plugin items. It does not yet add custom creature geometry, creature animations, placeable structure models, world textures, sounds, or a complete ARK inventory/HUD interface. Those require separate model, renderer, and UI work.
