"""
Imports a Blockbench hearth (Java Block/Item format, any number of textures) into the mod. Run from
the project root:
    python tools/import_hearth.py <file.bbmodel> <block name>
    python tools/import_hearth.py F:/BlockBench/Hearth/redstone_hearth_luxe.bbmodel fancy_redstone_hearth

Writes models/block/<block name>.json. Every texture must be linked to a png in
textures/blocks/ (Blockbench "save texture" next to the mod's other block textures); the model
refers to them as chunkcomfort:blocks/<png name>. Faces on the redstone quarter of
redstone_hearth.png (bottom-left) glow in game, see ModModels.bakeHearthGlow.
"""
import json, os, sys

ROOT = "src/main/resources/assets/chunkcomfort"
VALID_ANGLES = (-45, -22.5, 0, 22.5, 45)


def num(v):
    v = round(v, 5)
    return int(v) if v == int(v) else v


def main(bbmodel_path, name):
    with open(bbmodel_path, encoding="utf-8") as f:
        model = json.load(f)
    if model["meta"].get("box_uv"):
        sys.exit("Model uses box UV, switch it to per-face UV in Blockbench first")

    # Texture key per texture: the png's name without extension, also the key in the model
    keys, by_uuid = [], {}
    for i, tex in enumerate(model.get("textures", [])):
        png = os.path.basename(tex.get("relative_path") or tex.get("path") or tex["name"])
        key = os.path.splitext(png)[0]
        if not os.path.isfile(os.path.join(ROOT, "textures/blocks", key + ".png")):
            sys.exit(f"Texture {png} is not in {ROOT}/textures/blocks, save it there first")
        keys.append(key)
        by_uuid[tex.get("uuid")] = i

    # Face UVs are in project resolution units, the model wants 0-16
    tex_w = model["resolution"]["width"] / 16.0
    tex_h = model["resolution"]["height"] / 16.0

    elements, used = [], {}
    for e in model["elements"]:
        if e.get("type", "cube") != "cube" or not e.get("export", True):
            continue
        frm = [v - e.get("inflate", 0) for v in e["from"]]
        to = [v + e.get("inflate", 0) for v in e["to"]]
        if min(frm) < -16 or max(to) > 32:
            sys.exit(f"Cube '{e['name']}' is outside -16..32, Minecraft 1.12 refuses the model")

        out = {"from": [num(v) for v in frm], "to": [num(v) for v in to]}
        if not e.get("shade", True):
            out["shade"] = False

        rotation = e.get("rotation") or [0, 0, 0]
        axes = [i for i in range(3) if rotation[i]]
        if len(axes) > 1:
            sys.exit(f"Cube '{e['name']}' is rotated on more than one axis, Minecraft 1.12 only allows one")
        if axes:
            angle = rotation[axes[0]]
            if angle not in VALID_ANGLES:
                sys.exit(f"Cube '{e['name']}' is rotated {angle}, only -45/-22.5/22.5/45 work in 1.12")
            out["rotation"] = {"origin": [num(v) for v in e["origin"]], "axis": "xyz"[axes[0]], "angle": num(angle)}
            if e.get("rescale"):
                out["rotation"]["rescale"] = True

        faces = {}
        for side, face in e["faces"].items():
            ref = face.get("texture")
            if ref is None:
                continue
            index = ref if isinstance(ref, int) else by_uuid.get(ref)
            if index is None or index >= len(keys):
                sys.exit(f"Cube '{e['name']}' {side} face uses an unknown texture {ref}")
            u1, v1, u2, v2 = face["uv"]
            faces[side] = {"uv": [num(u1 / tex_w), num(v1 / tex_h), num(u2 / tex_w), num(v2 / tex_h)],
                           "texture": "#" + keys[index]}
            if face.get("rotation"):
                faces[side]["rotation"] = face["rotation"]
            used[keys[index]] = used.get(keys[index], 0) + 1
        out["faces"] = faces
        elements.append(out)

    textures = {k: f"chunkcomfort:blocks/{k}" for k in keys if k in used}
    # Breaking particles from the most used texture
    textures["particle"] = f"chunkcomfort:blocks/{max(used, key=used.get)}"
    data = {"parent": "block/block", "textures": textures, "elements": elements}
    if model.get("display"):
        data["display"] = model["display"]

    model_path = os.path.join(ROOT, f"models/block/{name}.json")
    with open(model_path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    print(f"Wrote {model_path} ({len(elements)} cubes, textures {', '.join(sorted(used))})")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
