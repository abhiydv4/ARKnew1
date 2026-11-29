#!/usr/bin/env python3
"""Build and validate the MinecraftARK Java 26.2 item resource pack.

All artwork is original procedural pixel art. The generator intentionally reads
items.yml as the source of truth so plugin item IDs cannot silently drift.
"""
from __future__ import annotations

import json
import re
import shutil
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "resourcepack"
ITEMS_FILE = ROOT / "src/main/resources/items.yml"
NAMESPACE = PACK / "assets/minecraftark"
ZIP_PATH = ROOT / "MinecraftARK-ResourcePack.zip"
MANIFEST_PATH = PACK / "minecraftark_manifest.json"
ROW = re.compile(
    r'^  ([a-z0-9_]+): \{name: "([^"]+)", material: ([A-Z0-9_]+),.*?category: ([a-z0-9_-]+)',
    re.MULTILINE,
)

PALETTE = {
    "resource": (145, 112, 69), "component": (113, 151, 159),
    "taming": (135, 91, 65), "food": (175, 79, 55),
    "creature-care": (165, 119, 73), "saddle": (125, 76, 45),
    "structure": (103, 112, 116), "creature-egg": (207, 184, 132),
    "artifact": (54, 174, 181), "trophy": (191, 151, 65),
    "station": (91, 105, 111), "ammunition": (139, 105, 67),
    "tool": (133, 130, 112), "fuel": (65, 65, 62),
}
TEK = (44, 191, 225)
INK = (30, 35, 38, 255)
WHITE = (238, 235, 216, 255)


def read_items():
    text = ITEMS_FILE.read_text(encoding="utf-8")
    rows = [
        {"id": m.group(1), "name": m.group(2), "material": m.group(3), "category": m.group(4)}
        for m in ROW.finditer(text)
    ]
    if not rows:
        raise SystemExit("ERROR: no inline item definitions found in items.yml")
    ids = [item["id"] for item in rows]
    duplicates = sorted({item_id for item_id in ids if ids.count(item_id) > 1})
    if duplicates:
        raise SystemExit(f"ERROR: duplicate item IDs in items.yml: {duplicates}")
    return rows


def item_color(item):
    item_id = item["id"]
    if item_id.startswith("tek_") or item_id in {"electronics", "polymer"}:
        return TEK
    if item["category"] == "artifact":
        return (65, 183, 177) if "artifact_" in item_id else PALETTE["artifact"]
    if "wyvern" in item_id:
        return {"fire": (196, 78, 42), "lightning": (194, 174, 58),
                "poison": (105, 158, 74), "ice": (103, 178, 211)}.get(
                    next((x for x in ("fire", "lightning", "poison", "ice") if x in item_id), ""), PALETTE[item["category"]])
    if item_id in {"wood", "thatch", "fiber"}:
        return {"wood": (139, 88, 47), "thatch": (185, 153, 91), "fiber": (126, 151, 91)}[item_id]
    if item_id in {"stone", "flint", "obsidian", "metal", "metal_ingot", "crystal"}:
        return {"stone": (133, 137, 137), "flint": (99, 109, 116), "obsidian": (70, 60, 83),
                "metal": (154, 160, 163), "metal_ingot": (189, 177, 135), "crystal": (65, 199, 221)}[item_id]
    if item_id in {"raw_meat", "cooked_meat", "prime_meat", "cooked_prime_meat", "spoiled_meat"}:
        return {"raw_meat": (174, 70, 62), "cooked_meat": (137, 76, 43),
                "prime_meat": (203, 80, 74), "cooked_prime_meat": (161, 93, 47),
                "spoiled_meat": (94, 105, 65)}[item_id]
    return PALETTE.get(item["category"], (179, 145, 77))


def draw_icon(item):
    item_id = item["id"]
    base = item_color(item)
    darker = tuple(max(0, c - 65) for c in base)
    lighter = tuple(min(255, c + 55) for c in base)
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    # Ground shadow and framed icon plate, matching a rugged survival-game inventory.
    d.ellipse((7, 52, 57, 60), fill=(0, 0, 0, 95))
    d.rounded_rectangle((7, 4, 57, 54), radius=7, fill=(25, 30, 32, 245), outline=(181, 164, 127, 255), width=2)
    d.rounded_rectangle((11, 8, 53, 50), radius=5, fill=(*darker, 255))
    d.rounded_rectangle((14, 11, 50, 47), radius=4, fill=(*base, 255))

    category = item["category"]
    cx, cy = 32, 29
    if category == "creature-egg" or item_id.endswith("_egg"):
        d.ellipse((20, 12, 44, 45), fill=(*darker, 255), outline=WHITE, width=1)
        d.ellipse((23, 11, 41, 42), fill=(*base, 255))
        d.ellipse((27, 15, 33, 23), fill=(*lighter, 255))
        d.ellipse((35, 29, 38, 33), fill=(90, 65, 42, 255))
    elif category == "artifact":
        d.polygon([(32, 11), (44, 23), (40, 40), (31, 46), (20, 38), (18, 23)],
                  fill=(*darker, 255), outline=WHITE)
        d.polygon([(32, 13), (40, 24), (36, 38), (30, 41), (23, 35), (22, 24)],
                  fill=(*base, 255))
        d.polygon([(32, 13), (34, 27), (22, 24)], fill=(*lighter, 255))
        d.line((34, 27, 36, 38), fill=(210, 247, 231, 255), width=2)
    elif category == "saddle":
        d.arc((17, 12, 47, 47), 180, 355, fill=(*darker, 255), width=9)
        d.arc((20, 13, 44, 43), 180, 355, fill=(*lighter, 255), width=3)
        d.line((20, 29, 16, 44), fill=(*darker, 255), width=4)
        d.line((44, 29, 48, 44), fill=(*darker, 255), width=4)
        d.line((24, 34, 40, 34), fill=WHITE, width=2)
    elif category == "station" or category == "structure":
        d.rectangle((19, 18, 45, 42), fill=(*darker, 255), outline=WHITE, width=1)
        d.rectangle((23, 22, 41, 38), fill=(*base, 255))
        d.line((25, 26, 39, 26), fill=(*lighter, 255), width=3)
        d.rectangle((27, 42, 37, 46), fill=(*darker, 255))
        if "tek" in item_id:
            d.polygon([(32, 13), (37, 22), (32, 28), (27, 22)], fill=(*TEK, 255))
    elif category == "ammunition":
        d.polygon([(32, 10), (39, 25), (35, 43), (29, 43), (25, 25)],
                  fill=(*darker, 255), outline=WHITE)
        d.polygon([(32, 10), (35, 25), (32, 43), (29, 25)], fill=(*lighter, 255))
        d.line((32, 43, 32, 48), fill=WHITE, width=2)
    elif category in {"food", "taming", "creature-care"}:
        if "berry" in item_id:
            for x, y in [(24, 23), (33, 18), (40, 27), (29, 33), (38, 38)]:
                d.ellipse((x-5, y-5, x+5, y+5), fill=(*base, 255), outline=WHITE)
            d.line((31, 17, 34, 12), fill=(107, 145, 75, 255), width=3)
        elif "milk" in item_id or "narcotic" in item_id or "venom" in item_id or "gasoline" in item_id:
            d.polygon([(24, 14), (40, 14), (38, 43), (26, 43)], fill=(*base, 255), outline=WHITE)
            d.rectangle((27, 10, 37, 15), fill=(*lighter, 255))
            d.line((28, 28, 36, 28), fill=WHITE, width=2)
        else:
            d.ellipse((17, 19, 47, 42), fill=(*darker, 255), outline=WHITE)
            d.ellipse((20, 16, 44, 39), fill=(*base, 255))
            d.arc((23, 19, 39, 34), 190, 320, fill=(*lighter, 255), width=3)
    elif item_id in {"wood", "thatch", "fiber", "hide", "chitin", "keratin"}:
        d.polygon([(16, 24), (44, 15), (49, 36), (21, 44)], fill=(*darker, 255), outline=WHITE)
        d.line((20, 25, 42, 19), fill=(*lighter, 255), width=3)
        d.line((23, 33, 45, 27), fill=(*lighter, 255), width=2)
    elif item_id in {"stone", "flint", "obsidian", "metal", "metal_ingot", "crystal"}:
        d.polygon([(16, 35), (21, 17), (35, 12), (48, 26), (42, 43), (23, 45)],
                  fill=(*darker, 255), outline=WHITE)
        d.polygon([(21, 33), (24, 20), (35, 15), (43, 27), (39, 39), (25, 41)],
                  fill=(*base, 255))
        d.line((24, 21, 35, 16), fill=(*lighter, 255), width=3)
    else:
        # A deterministic emblem gives each remaining item a recognizable silhouette.
        d.rounded_rectangle((19, 15, 45, 43), radius=5, fill=(*darker, 255), outline=WHITE)
        d.polygon([(cx, 17), (40, cy), (cx, 39), (24, cy)], fill=(*lighter, 255))
        d.text((cx-3, 25), item_id[0].upper(), fill=INK, stroke_width=0)

    # Small category pip and unique two-character item mark.
    pip_color = TEK if "tek" in item_id else lighter
    d.ellipse((45, 42, 52, 49), fill=(*pip_color, 255), outline=INK)
    return im


def validate(rows):
    expected = {item["id"] for item in rows}
    item_dir = NAMESPACE / "items"
    model_dir = NAMESPACE / "models/item"
    texture_dir = NAMESPACE / "textures/item"
    actual = {
        "item definitions": {p.stem for p in item_dir.glob("*.json")},
        "models": {p.stem for p in model_dir.glob("*.json")},
        "textures": {p.stem for p in texture_dir.glob("*.png")},
    }
    errors = []
    for kind, found in actual.items():
        missing, extra = sorted(expected - found), sorted(found - expected)
        if missing or extra:
            errors.append(f"{kind}: missing={missing}, extra={extra}")
    if errors:
        raise SystemExit("RESOURCE PACK VALIDATION FAILED:\n" + "\n".join(errors))

    for item in rows:
        item_id = item["id"]
        definition = json.loads((item_dir / f"{item_id}.json").read_text())
        model = json.loads((model_dir / f"{item_id}.json").read_text())
        if definition["model"]["model"] != f"minecraftark:item/{item_id}":
            errors.append(f"{item_id}: item definition points to wrong model")
        if model["textures"]["layer0"] != f"minecraftark:item/{item_id}":
            errors.append(f"{item_id}: model points to wrong texture")
        with Image.open(texture_dir / f"{item_id}.png") as texture:
            if texture.size != (64, 64) or texture.mode != "RGBA":
                errors.append(f"{item_id}: expected 64x64 RGBA texture")
    if errors:
        raise SystemExit("RESOURCE PACK VALIDATION FAILED:\n" + "\n".join(errors))

    with zipfile.ZipFile(ZIP_PATH) as archive:
        names = set(archive.namelist())
        required = {"pack.mcmeta", "minecraftark_manifest.json"}
        if not required.issubset(names):
            raise SystemExit(f"ZIP validation failed: missing {sorted(required - names)}")
        for folder in ("assets/minecraftark/items/", "assets/minecraftark/models/item/", "assets/minecraftark/textures/item/"):
            count = sum(name.startswith(folder) for name in names)
            if count != len(rows):
                raise SystemExit(f"ZIP validation failed: {folder} has {count}, expected {len(rows)}")


def main():
    rows = read_items()
    # Delete generated namespace first so removed IDs cannot survive as stale assets.
    if NAMESPACE.exists():
        shutil.rmtree(NAMESPACE)
    NAMESPACE.mkdir(parents=True)
    for folder in ("items", "models/item", "textures/item"):
        (NAMESPACE / folder).mkdir(parents=True, exist_ok=True)

    for item in rows:
        item_id = item["id"]
        (NAMESPACE / "items" / f"{item_id}.json").write_text(
            json.dumps({"model": {"type": "minecraft:model", "model": f"minecraftark:item/{item_id}"}}, indent=2) + "\n"
        )
        (NAMESPACE / "models/item" / f"{item_id}.json").write_text(
            json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"minecraftark:item/{item_id}"}}, indent=2) + "\n"
        )
        draw_icon(item).save(NAMESPACE / "textures/item" / f"{item_id}.png")

    manifest = {
        "project": "MinecraftARK",
        "reference": "ARK: Survival Evolved",
        "minecraft_java": "26.2",
        "resource_pack_format": 88,
        "namespace": "minecraftark",
        "item_count": len(rows),
        "items": rows,
    }
    MANIFEST_PATH.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    with zipfile.ZipFile(ZIP_PATH, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in PACK.rglob("*"):
            if path.is_file() and path.name not in {"generate.py"}:
                archive.write(path, path.relative_to(PACK).as_posix())

    validate(rows)
    category_counts = {}
    for item in rows:
        category_counts[item["category"]] = category_counts.get(item["category"], 0) + 1
    print(f"PASS: generated and validated {len(rows)} items")
    print(f"PASS: {len(rows)} item definitions, {len(rows)} models, {len(rows)} textures")
    print("Categories: " + ", ".join(f"{key}={value}" for key, value in sorted(category_counts.items())))
    print(f"ZIP: {ZIP_PATH} ({ZIP_PATH.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
