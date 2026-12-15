#!/usr/bin/env python3
"""Build the Puffle for the game from the uploaded model: one mesh, one atlas.

The upload (puffle (1).glb) has three parts with three materials and two textures:
  * Object_1: the body, texture body (head of the atlas)
  * Object_2: the eyes, texture eyes (white with the black pupil)
  * Object_0: the grey part, one flat grey colour and no texture

The game draws a model with one texture, so this tool packs the two textures and the grey
colour into one 512 atlas and merges the three parts into one mesh. The UVs of every part
stay their own:
  * body: the wrapped UV of the upload, scaled into the top-left 0.75 of the atlas
  * eyes: the UV of the upload, fitted round the eye island at the bottom right, with the
    eye texture at its own 1:1 scale in the middle of the island
  * grey part: one flat grey point on the grey square
The model is turned from Z-up to Y-up: (x, y, z) -> (x, z, -y).
The owner of the model, the licence and the source stay in the GLB extras.

Source: puffle (1).glb in the project folder (Sketchfab, CC-BY-4.0).
Output:
  app/src/main/assets/models/puffle.glb    (Puffle, char_puffle4)
  out/puffle_atlas.png                      the atlas the model uses

A second file is built from the same upload for the second Puffle character
(Puffle 2, char_puffle6):
  python3 tools/puffle_build.py --out app/src/main/assets/models/puffle2.glb \\
      --atlas out/puffle2_atlas.png --name "Puffle 2"

Run: python3 tools/puffle_build.py
"""
import argparse
import io
import json
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ATLAS = 512
BODY_SIDE = 384        # body island: 0.75 of the atlas
BODY_UV = 0.75         # body UV scale into that island
EYE_SIDE = 128         # eye island: bottom right
EYE_UV_SIDE = 0.20     # the eye UV fit inside an island of 0.20 of the atlas
EYE_CENTRE = 0.875     # centre of the eye island in UV
GREY_XY = (416, 160)   # top left corner of the grey square
GREY_SIDE = 64
GREY_UV = (0.875, 0.375)

COMP = {5120: "b", 5121: "B", 5122: "h", 5123: "H", 5125: "I", 5126: "f"}


def stop(message):
    print("STOP: " + message)
    raise SystemExit(1)


def read_glb(path):
    data = Path(path).read_bytes()
    if data[:4] != b"glTF":
        stop(f"{path} is not a .glb model.")
    off = 12
    js = None
    binc = None
    while off < len(data):
        clen, ctype = struct.unpack_from("<II", data, off)
        off += 8
        body = data[off:off + clen]
        if ctype == 0x4E4F534A:
            js = json.loads(body)
        elif ctype == 0x004E4942:
            binc = body
        off += clen
    if js is None or binc is None:
        stop(f"{path} has no JSON or BIN chunk.")
    return js, binc


def read_accessor(js, binc, idx, comps):
    acc = js["accessors"][idx]
    bv = js["bufferViews"][acc["bufferView"]]
    start = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    dtype = "<" + COMP[acc["componentType"]]
    arr = np.frombuffer(binc, dtype=dtype, count=acc["count"] * comps, offset=start)
    return arr.reshape(acc["count"], comps)


def read_image(js, binc, index):
    img = js["images"][index]
    bv = js["bufferViews"][img["bufferView"]]
    start = bv.get("byteOffset", 0)
    return Image.open(io.BytesIO(binc[start:start + bv["byteLength"]])).convert("RGB")


def linear_to_srgb(v):
    return 12.92 * v if v <= 0.0031308 else 1.055 * (v ** (1 / 2.4)) - 0.055


def main():
    parser = argparse.ArgumentParser(description="Build a Puffle GLB from puffle (1).glb.")
    parser.add_argument("--src", default="puffle (1).glb", help="the uploaded model")
    parser.add_argument("--out", default="app/src/main/assets/models/puffle.glb", help="GLB to write")
    parser.add_argument("--atlas", default="out/puffle_atlas.png", help="atlas PNG to write")
    parser.add_argument("--name", default="Puffle", help="model name in the GLB")
    args = parser.parse_args()
    src = Path(args.src)
    out_glb = Path(args.out)
    out_atlas = Path(args.atlas)
    name = args.name
    if not src.is_file():
        stop(
            f"{args.src} is not in the project folder. Put the Puffle model there "
            f"(the same file name), then run this tool again. The game file in {out_glb} is kept."
        )

    js, binc = read_glb(src)

    # Sort the parts by what their material uses: no texture is the grey part, the small
    # texture is the eyes and the large texture is the body.
    parts = []
    for mesh in js["meshes"]:
        pr = mesh["primitives"][0]
        mat = js["materials"][pr["material"]]
        pbr = mat["pbrMetallicRoughness"]
        pos = read_accessor(js, binc, pr["attributes"]["POSITION"], 3).astype(np.float64)
        nrm = read_accessor(js, binc, pr["attributes"]["NORMAL"], 3).astype(np.float64)
        uv = read_accessor(js, binc, pr["attributes"]["TEXCOORD_0"], 2).astype(np.float64)
        idx = read_accessor(js, binc, pr["indices"], 1).astype(np.int64).ravel()
        if "baseColorTexture" in pbr:
            tex_idx = pbr["baseColorTexture"]["index"]
            img_idx = js["textures"][tex_idx]["source"]
            tex = read_image(js, binc, img_idx)
            kind = "eyes" if max(tex.size) <= 64 else "body"
        else:
            factor = pbr.get("baseColorFactor", [1.0, 1.0, 1.0, 1.0])[0]
            value = round(255 * linear_to_srgb(min(1.0, max(0.0, factor))))
            tex = Image.new("RGB", (8, 8), (value, value, value))
            kind = "grey"
        parts.append(dict(kind=kind, pos=pos, nrm=nrm, uv=uv, idx=idx, tex=tex, mesh=mesh.get("name")))
    kinds = {p["kind"] for p in parts}
    if kinds != {"body", "eyes", "grey"}:
        stop(f"the upload must have a body, an eyes part and a grey part; found {sorted(kinds)}.")

    body = next(p for p in parts if p["kind"] == "body")
    eyes = next(p for p in parts if p["kind"] == "eyes")
    grey = next(p for p in parts if p["kind"] == "grey")

    # The atlas: body top-left, eyes bottom-right, grey square on the right.
    body_px = np.array(body["tex"]).reshape(-1, 3)
    keys, counts = np.unique(body_px, axis=0, return_counts=True)
    bg = tuple(int(v) for v in keys[counts.argmax()])
    atlas = Image.new("RGB", (ATLAS, ATLAS), bg)
    atlas.paste(body["tex"].resize((BODY_SIDE, BODY_SIDE), Image.BILINEAR), (0, 0))
    # The eye island is white, with the eye texture at 1:1 in its middle: one UV unit of the
    # upload then covers the same texels as in the eye texture.
    eye_corner = eyes["tex"].getpixel((0, 0))
    eye_x0 = ATLAS - EYE_SIDE
    atlas.paste(Image.new("RGB", (EYE_SIDE, EYE_SIDE), eye_corner), (eye_x0, eye_x0))
    ew, eh = eyes["tex"].size
    atlas.paste(eyes["tex"], (eye_x0 + (EYE_SIDE - ew) // 2, eye_x0 + (EYE_SIDE - eh) // 2))
    grey_rgb = grey["tex"].getpixel((0, 0))
    atlas.paste(Image.new("RGB", (GREY_SIDE, GREY_SIDE), grey_rgb), GREY_XY)

    # Body UV: the wrapped UV of the upload, scaled into the body island.
    body["uv"] = (body["uv"] - np.floor(body["uv"])) * BODY_UV
    # Eyes UV: fit the UV box round the eye island, keeping the shape of the eye.
    lo = eyes["uv"].min(0)
    hi = eyes["uv"].max(0)
    centre = (lo + hi) / 2.0
    scale = EYE_UV_SIDE / float((hi - lo).max())
    eyes["uv"] = EYE_CENTRE + (eyes["uv"] - centre) * scale
    # Grey part: one flat point on the grey square.
    grey["uv"] = np.tile(np.array(GREY_UV), (len(grey["uv"]), 1))

    # Turn the model from Z-up to Y-up and join the parts into one mesh.
    positions, normals, uvs, indices = [], [], [], []
    base = 0
    for p in [grey, body, eyes]:
        pos = np.stack([p["pos"][:, 0], p["pos"][:, 2], -p["pos"][:, 1]], 1)
        nrm = np.stack([p["nrm"][:, 0], p["nrm"][:, 2], -p["nrm"][:, 1]], 1)
        positions.append(pos)
        normals.append(nrm)
        uvs.append(p["uv"])
        indices.append(p["idx"] + base)
        base += len(pos)
    pos = np.concatenate(positions).astype(np.float32)
    nrm = np.concatenate(normals).astype(np.float32)
    nrm /= np.maximum(np.linalg.norm(nrm, axis=1, keepdims=True), 1e-9)
    uv = np.concatenate(uvs).astype(np.float32)
    idx = np.concatenate(indices).astype(np.uint16)
    if len(pos) >= 65536:
        stop("too many vertices for a 16-bit index")

    png = io.BytesIO()
    atlas.save(png, format="PNG")
    png_bytes = png.getvalue()

    def pad4(data, fill=b"\x00"):
        return data + fill * ((4 - len(data) % 4) % 4)

    pos_b = pos.tobytes()
    nrm_b = nrm.tobytes()
    uv_b = uv.tobytes()
    idx_b = pad4(idx.tobytes())
    img_b = pad4(png_bytes)
    bin_buf = pos_b + nrm_b + uv_b + idx_b + img_b
    views = [
        {"buffer": 0, "byteOffset": 0, "byteLength": len(pos_b), "target": 34962},
        {"buffer": 0, "byteOffset": len(pos_b), "byteLength": len(nrm_b), "target": 34962},
        {"buffer": 0, "byteOffset": len(pos_b) + len(nrm_b), "byteLength": len(uv_b), "target": 34962},
        {"buffer": 0, "byteOffset": len(pos_b) + len(nrm_b) + len(uv_b), "byteLength": len(idx) * 2,
         "target": 34963},
        {"buffer": 0, "byteOffset": len(pos_b) + len(nrm_b) + len(uv_b) + len(idx_b),
         "byteLength": len(png_bytes)},
    ]
    slug = name.lower().replace(" ", "_")
    extras = js.get("asset", {}).get("extras", {})
    out = {
        "asset": {
            "version": "2.0",
            "generator": f"puffle_build.py (one mesh, one 512 atlas from {src.name})",
            "extras": extras,
        },
        "scene": 0,
        "scenes": [{"name": name, "nodes": [0]}],
        "nodes": [{"name": name, "mesh": 0}],
        "meshes": [{
            "name": name,
            "primitives": [{
                "attributes": {"POSITION": 0, "NORMAL": 1, "TEXCOORD_0": 2},
                "indices": 3, "material": 0, "mode": 4,
            }],
        }],
        "materials": [{
            "name": f"{slug}_atlas", "doubleSided": True,
            "pbrMetallicRoughness": {"baseColorTexture": {"index": 0}, "metallicFactor": 0.0},
        }],
        "textures": [{"sampler": 0, "source": 0}],
        "images": [{"bufferView": 4, "mimeType": "image/png"}],
        "samplers": [{"magFilter": 9729, "minFilter": 9987, "wrapS": 33071, "wrapT": 33071}],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": len(pos), "type": "VEC3",
             "min": [float(v) for v in pos.min(0)], "max": [float(v) for v in pos.max(0)]},
            {"bufferView": 1, "componentType": 5126, "count": len(nrm), "type": "VEC3"},
            {"bufferView": 2, "componentType": 5126, "count": len(uv), "type": "VEC2"},
            {"bufferView": 3, "componentType": 5123, "count": len(idx), "type": "SCALAR"},
        ],
        "bufferViews": views,
        "buffers": [{"byteLength": len(bin_buf)}],
    }
    json_b = pad4(json.dumps(out, separators=(",", ":")).encode("utf-8"), b" ")
    glb = (
        b"glTF" + struct.pack("<II", 2, 12 + 8 + len(json_b) + 8 + len(bin_buf))
        + struct.pack("<I", len(json_b)) + b"JSON" + json_b
        + struct.pack("<I", len(bin_buf)) + b"BIN\x00" + bin_buf
    )
    out_glb.parent.mkdir(parents=True, exist_ok=True)
    out_glb.write_bytes(glb)
    out_atlas.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(out_atlas)

    print(f"source {src}: body {len(body['pos'])} verts, eyes {len(eyes['pos'])} verts, "
          f"grey {len(grey['pos'])} verts; body texture {body['tex'].size}, "
          f"eye texture {eyes['tex'].size}, grey {grey_rgb}")
    print(f"output {out_glb}: {len(pos)} verts, {len(idx) // 3} triangles, "
          f"{len(glb)} bytes, atlas {ATLAS}px")
    print(f"  body UV 0..{BODY_UV:.2f}, eyes UV round ({EYE_CENTRE:.3f}, {EYE_CENTRE:.3f}), "
          f"grey UV {GREY_UV}")
    print(f"  atlas saved to {out_atlas}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
