#!/usr/bin/env python3
"""Generate MinecraftARK item models and original ARK-inspired pixel icons."""
from pathlib import Path
import json, re, zipfile
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "resourcepack"
ITEMS = ROOT / "src/main/resources/items.yml"
NS = OUT / "assets/minecraftark"
COLORS = {
 "wood": (126, 78, 39), "stone": (132, 137, 139), "metal": (157, 170, 177),
 "crystal": (65, 204, 225), "food": (173, 73, 48), "berry": (125, 35, 92),
 "hide": (139, 91, 54), "fiber": (157, 153, 100), "chitin": (103, 126, 83),
 "egg": (207, 186, 133), "artifact": (77, 190, 193), "tek": (42, 190, 224),
 "station": (104, 115, 122), "saddle": (120, 68, 40), "oil": (45, 43, 40),
 "default": (179, 145, 77),
}

def color_for(item_id):
 s=item_id.lower()
 if "tek" in s or "electronics" in s or "polymer" in s: return COLORS["tek"]
 if "egg" in s: return COLORS["egg"]
 if "artifact" in s or "trophy" in s or "altar" in s: return COLORS["artifact"]
 if "saddle" in s: return COLORS["saddle"]
 if any(k in s for k in ("crystal","gem")): return COLORS["crystal"]
 if any(k in s for k in ("wood","thatch","fiber")): return COLORS["wood"] if "wood" in s else COLORS["fiber"]
 if any(k in s for k in ("stone","flint","obsidian")): return COLORS["stone"]
 if any(k in s for k in ("meat","narcoberry","rockarrot","berry","milk")): return COLORS["food"]
 if any(k in s for k in ("hide","keratin","chitin","horn")): return COLORS["hide"]
 if any(k in s for k in ("oil","gasoline","powder")): return COLORS["oil"]
 if any(k in s for k in ("forge","smithy","bench","grill","cooker","grinder","campfire","mortar","replicator","bin","incubator","nest")): return COLORS["station"]
 return COLORS["default"]

def icon(item_id):
 base=color_for(item_id); dark=tuple(max(0,c//2) for c in base); light=tuple(min(255,c+55) for c in base)
 im=Image.new("RGBA",(64,64),(0,0,0,0)); d=ImageDraw.Draw(im)
 d.ellipse((8,49,57,59),fill=(0,0,0,90))
 s=item_id.lower()
 if "egg" in s:
  d.ellipse((17,8,47,54),fill=dark); d.ellipse((20,7,44,51),fill=base); d.ellipse((25,12,32,23),fill=light)
 elif "wood" in s or "thatch" in s:
  d.polygon([(9,19),(47,10),(55,42),(17,53)],fill=dark)
  d.polygon([(12,16),(46,9),(51,38),(17,47)],fill=base)
  d.line((18,20,42,15),fill=light,width=3); d.line((22,31,46,25),fill=dark,width=2)
 elif "crystal" in s or "artifact" in s or "gem" in s:
  d.polygon([(31,5),(48,22),(41,49),(24,57),(12,32)],fill=dark)
  d.polygon([(31,7),(44,23),(38,45),(24,51),(16,31)],fill=base)
  d.polygon([(31,7),(34,28),(16,31)],fill=light)
 elif "meat" in s:
  d.ellipse((11,18,52,48),fill=dark); d.ellipse((14,14,49,44),fill=base)
  d.ellipse((28,19,43,29),fill=light); d.line((15,35,41,39),fill=dark,width=3)
 elif "stone" in s or "flint" in s or "metal" in s or "obsidian" in s:
  d.polygon([(9,37),(18,15),(39,9),(55,29),(45,49),(20,54)],fill=dark)
  d.polygon([(13,35),(21,18),(39,13),(50,29),(42,44),(21,48)],fill=base)
  d.line((21,20,38,16),fill=light,width=3)
 elif "saddle" in s:
  d.arc((10,8,54,57),180,350,fill=dark,width=10); d.arc((14,10,50,51),180,350,fill=base,width=8)
  d.line((17,31,13,48),fill=dark,width=4); d.line((47,31,51,48),fill=dark,width=4)
 else:
  d.rounded_rectangle((13,12,51,51),radius=8,fill=dark)
  d.rounded_rectangle((17,9,47,46),radius=7,fill=base)
  d.polygon([(20,17),(43,15),(38,25),(21,29)],fill=light)
  d.line((21,38,42,34),fill=dark,width=3)
 return im

def main():
 text=ITEMS.read_text(encoding="utf-8")
 rows=re.findall(r'^  ([a-z0-9_]+): \{name: "([^"]+)", material: ([A-Z0-9_]+)',text,re.M)
 if not rows: raise SystemExit("No item definitions found in items.yml")
 (NS/"items").mkdir(parents=True,exist_ok=True)
 (NS/"models/item").mkdir(parents=True,exist_ok=True)
 (NS/"textures/item").mkdir(parents=True,exist_ok=True)
 for item_id,name,material in rows:
  (NS/"items"/(item_id+".json")).write_text(json.dumps({"model":{"type":"minecraft:model","model":f"minecraftark:item/{item_id}"}},indent=2)+"\n")
  (NS/"models/item"/(item_id+".json")).write_text(json.dumps({"parent":"minecraft:item/generated","textures":{"layer0":f"minecraftark:item/{item_id}"}},indent=2)+"\n")
  icon(item_id).save(NS/"textures/item"/(item_id+".png"))
 archive=ROOT/"MinecraftARK-ResourcePack.zip"
 with zipfile.ZipFile(archive,"w",zipfile.ZIP_DEFLATED) as z:
  for path in OUT.rglob("*"):
   if path.is_file() and path.name!="README.md" and path.name!="generate.py":
    z.write(path,path.relative_to(OUT))
 print(f"Generated {len(rows)} item icons and models: {archive}")

if __name__=="__main__": main()
