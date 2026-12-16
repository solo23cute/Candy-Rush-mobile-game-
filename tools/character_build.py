#!/usr/bin/env python3
"""Build the Candy City upload characters for the game.

Each upload is a 1,000,000-triangle Draco GLB with a 4096px albedo atlas and real UVs.
The game reads small models with wrap-around UVs:
  u = atan2(x, z) / 2*pi + 0.5          v = 0.5 - clamp(y * 0.25, -0.45, 0.45)
This tool decimates the sculpt on the same 110-cell grid as tools/penguin_build.py, samples
the albedo at every source vertex, bakes those colours into a 512px wrap-around texture
(so the face, eyes, belly and markings land in the right place), and writes:
  app/src/main/assets/models/<out>.glb        (POSITION, NORMAL and indices only)
  app/src/main/assets/textures/<out>_base.png (the baked 512px texture)

Run: python3 tools/character_build.py [--src-dir DIR]
"""
import argparse
import io
import json
import math
import os
import struct
import sys

import numpy as np
from PIL import Image

OUT_DIR = "app/src/main/assets"
TEX = 512
GRID = 110

# (upload file, output name, printed name)
MODELS = [
    ("blue_puffle (2).glb", "blue_puffle2", "Blue Puffle 2"),
    ("crystal_creature (1).glb", "crystal_creature2", "Crystal Creature 2"),
    ("cute penguin .glb", "cute_penguin", "Cute Penguin"),
    ("donut_sphere (2).glb", "donut_sphere2", "Donut Sphere 2"),
    ("fluffy_creature (2).glb", "fluffy_creature2", "Fluffy Creature 2"),
    ("fluffy_creature (3).glb", "fluffy_creature3", "Fluffy Creature 3"),
    ("galaxy_ram (1).glb", "galaxy_ram2", "Galaxy Ram 2"),
    ("penguin (1).glb", "penguin2", "Penguin 2"),
]


def stop(message):
    print("STOP: " + message)
    raise SystemExit(1)


def read_glb(path):
    data = open(path, "rb").read()
    if data[:4] != b"glTF":
        stop("%s is not a .glb model." % path)
    off, js, binc = 12, None, None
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
        stop("%s has no JSON or BIN chunk." % path)
    return js, binc


def load_draco(js, binc):
    try:
        import DracoPy
    except ImportError:
        stop("DracoPy is missing. Run: %s -m pip install DracoPy" % sys.executable)
    prim = js["meshes"][0]["primitives"][0]
    if "KHR_draco_mesh_compression" not in prim.get("extensions", {}):
        stop("model is not Draco packed.")
    bvs = js["bufferViews"]
    ext = prim["extensions"]["KHR_draco_mesh_compression"]
    bv = bvs[ext["bufferView"]]
    start = bv.get("byteOffset", 0)
    mesh = DracoPy.decode(binc[start:start + bv["byteLength"]])
    pos = np.asarray(mesh.points, dtype=np.float32).reshape(-1, 3)
    nrm = np.asarray(mesh.normals, dtype=np.float32).reshape(-1, 3)
    if nrm.shape[0] != pos.shape[0]:
        nrm = np.zeros_like(pos)
        nrm[:, 1] = 1.0
    uv = np.asarray(mesh.tex_coord, dtype=np.float32).reshape(-1, 2)
    faces = np.asarray(mesh.faces, dtype=np.int64).reshape(-1, 3)
    return pos, nrm, uv, faces


def load_albedo(js, binc, max_side=1024):
    images = js.get("images", [])
    if not images:
        return None
    img = None
    for im in images:
        if im.get("name") == "albedo":
            img = im
            break
    if img is None:
        img = images[0]
    bv_ref = img.get("bufferView")
    if bv_ref is None:
        for ext in img.get("extensions", {}).values():
            if "bufferView" in ext:
                bv_ref = ext["bufferView"]
                break
    if bv_ref is None:
        return None
    bv = js["bufferViews"][bv_ref]
    start = bv.get("byteOffset", 0)
    bmp = Image.open(io.BytesIO(binc[start:start + bv["byteLength"]])).convert("RGB")
    if max(bmp.size) > max_side:
        bmp = bmp.resize((max_side, max_side), Image.LANCZOS)
    return np.asarray(bmp, dtype=np.float32)


def sample_albedo(albedo, uv):
    """Bilinear sample of the atlas at every vertex UV (wrapped)."""
    h, w = albedo.shape[:2]
    u = np.mod(uv[:, 0], 1.0) * w - 0.5
    v = np.mod(uv[:, 1], 1.0) * h - 0.5
    x0 = np.floor(u).astype(np.int64)
    y0 = np.floor(v).astype(np.int64)
    fx = (u - x0)[:, None]
    fy = (v - y0)[:, None]
    x0 %= w
    y0 %= h
    x1 = (x0 + 1) % w
    y1 = (y0 + 1) % h
    c00 = albedo[y0, x0]
    c10 = albedo[y0, x1]
    c01 = albedo[y1, x0]
    c11 = albedo[y1, x1]
    return (c00 * (1 - fx) + c10 * fx) * (1 - fy) + (c01 * (1 - fx) + c11 * fx) * fy


def decimate(pos, nrm, col, idx, grid=GRID):
    lo, hi = pos.min(axis=0), pos.max(axis=0)
    span = np.maximum(hi - lo, 1e-6)
    cell = np.minimum(((pos - lo) / span * grid).astype(np.int32), grid - 1)
    key = (cell[:, 0].astype(np.int64) * grid + cell[:, 1]) * grid + cell[:, 2]
    uniq, inv = np.unique(key, return_inverse=True)
    count = np.bincount(inv).astype(np.float32)
    npos = np.zeros((len(uniq), 3), dtype=np.float32)
    nnrm = np.zeros((len(uniq), 3), dtype=np.float32)
    ncol = np.zeros((len(uniq), 3), dtype=np.float32)
    np.add.at(npos, inv, pos)
    np.add.at(nnrm, inv, nrm)
    np.add.at(ncol, inv, col)
    npos /= count[:, None]
    nnrm /= count[:, None]
    ncol /= count[:, None]
    # Keep the normals unit length after averaging.
    nl = np.maximum(np.linalg.norm(nnrm, axis=1, keepdims=True), 1e-9)
    nnrm = (nnrm / nl).astype(np.float32)
    t = inv[idx]
    keep = (t[:, 0] != t[:, 1]) & (t[:, 1] != t[:, 2]) & (t[:, 0] != t[:, 2])
    return npos, nnrm, np.clip(ncol, 0, 255), t[keep]


def uv_of(pos):
    u = np.arctan2(pos[:, 0], pos[:, 2]) / (2 * math.pi) + 0.5
    v = 0.5 - np.clip(pos[:, 1] * 0.25, -0.45, 0.45)
    return u, v


def bake(pos, col, idx, fill_rgb):
    """Fill the 512px wrap texture by drawing every triangle in the game UV space."""
    u, v = uv_of(pos)
    px = u * (TEX - 1)
    py = v * (TEX - 1)
    tex = np.zeros((TEX, TEX, 3), dtype=np.float32)
    seen = np.zeros((TEX, TEX), dtype=bool)
    col = np.asarray(col, dtype=np.float32)
    for t in idx:
        x, vs = px[t].copy(), py[t]
        # A triangle that crosses the back seam is moved to one side of the texture.
        if x.max() - x.min() > TEX * 0.5:
            x = np.where(x < TEX * 0.5, x + TEX, x)
        x0, x1 = int(np.floor(x.min())), int(np.ceil(x.max())) + 1
        y0, y1 = int(np.floor(vs.min())), int(np.ceil(vs.max())) + 1
        y0, y1 = max(y0, 0), min(y1, TEX)
        if x1 <= x0 or y1 <= y0:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        ax, ay = x[1] - x[0], vs[1] - vs[0]
        bx, by = x[2] - x[0], vs[2] - vs[0]
        den = ax * by - ay * bx
        if abs(den) < 1e-9:
            continue
        w1 = ((gx - x[0]) * by - (gy - vs[0]) * bx) / den
        w2 = (ax * (gy - vs[0]) - ay * (gx - x[0])) / den
        w0 = 1.0 - w1 - w2
        inside = (w0 >= -0.02) & (w1 >= -0.02) & (w2 >= -0.02)
        if not inside.any():
            continue
        c = (w0[inside, None] * col[t[0]] + w1[inside, None] * col[t[1]]
             + w2[inside, None] * col[t[2]])
        sy = gy[inside].astype(int)
        sx = np.mod(gx[inside].astype(int), TEX)
        tex[sy, sx] = np.clip(c, 0, 255)
        seen[sy, sx] = True
    # Close small gaps between triangles with the nearest painted colour.
    for _ in range(4):
        grow = seen.copy()
        acc = tex.copy()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            src_seen = np.roll(np.roll(seen, dy, 0), dx, 1)
            src_col = np.roll(np.roll(tex, dy, 0), dx, 1)
            good = src_seen & ~grow
            acc[good] = src_col[good]
            grow |= good
        tex, seen = acc, grow
    # Pixels that are not on the model take the body colour, so no eye mask is made there.
    tex[~seen] = np.asarray(fill_rgb, dtype=np.float32)
    return Image.fromarray(np.clip(tex, 0, 255).astype(np.uint8))


def write_glb(path, pos, nrm, idx):
    """A small, plain GLB: positions, normals and indices, no texture places."""
    pos = np.asarray(pos, dtype=np.float32)
    nrm = np.asarray(nrm, dtype=np.float32)
    idx = np.asarray(idx, dtype=np.uint32).reshape(-1)
    bin_parts = [pos.tobytes(), nrm.tobytes(), idx.tobytes()]
    pad = (-len(b"".join(bin_parts))) % 4
    bin_parts.append(b"\x00" * pad)
    blob = b"".join(bin_parts)
    gltf = {
        "asset": {"version": "2.0", "generator": "Candy Rush character builder"},
        "scene": 0,
        "scenes": [{"nodes": [0]}],
        "nodes": [{"mesh": 0}],
        "meshes": [{"primitives": [{
            "attributes": {"POSITION": 0, "NORMAL": 1},
            "indices": 2, "material": 0,
        }]}],
        "materials": [{"pbrMetallicRoughness": {
            "baseColorFactor": [1, 1, 1, 1], "metallicFactor": 0.0, "roughnessFactor": 0.6,
        }, "doubleSided": False}],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": len(pos), "type": "VEC3",
             "min": pos.min(axis=0).tolist(), "max": pos.max(axis=0).tolist()},
            {"bufferView": 1, "componentType": 5126, "count": len(nrm), "type": "VEC3"},
            {"bufferView": 2, "componentType": 5125, "count": len(idx), "type": "SCALAR"},
        ],
        "bufferViews": [
            {"buffer": 0, "byteOffset": 0, "byteLength": len(pos) * 12, "target": 34962},
            {"buffer": 0, "byteOffset": len(pos) * 12, "byteLength": len(nrm) * 12, "target": 34962},
            {"buffer": 0, "byteOffset": len(pos) * 12 + len(nrm) * 12,
             "byteLength": len(idx) * 4, "target": 34963},
        ],
        "buffers": [{"byteLength": len(blob)}],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode()
    js += b" " * ((-len(js)) % 4)
    total = 12 + 8 + len(js) + 8 + len(blob)
    out = io.BytesIO()
    out.write(struct.pack("<III", 0x46546C67, 2, total))
    out.write(struct.pack("<II", len(js), 0x4E4F534A))
    out.write(js)
    out.write(struct.pack("<II", len(blob), 0x004E4942))
    out.write(blob)
    with open(path, "wb") as f:
        f.write(out.getvalue())


def build(src_path, out_name, print_name):
    js, binc = read_glb(src_path)
    pos, nrm, uv, faces = load_draco(js, binc)
    albedo = load_albedo(js, binc)
    if albedo is None:
        stop("%s has no albedo image." % src_path)
    col = sample_albedo(albedo, uv)
    npos, nnrm, ncol, nfaces = decimate(pos, nrm, col, faces)
    fill = np.median(ncol.reshape(-1, 3), axis=0)
    tex = bake(npos, ncol, nfaces, fill)
    out_glb = os.path.join(OUT_DIR, "models", out_name + ".glb")
    out_tex = os.path.join(OUT_DIR, "textures", out_name + "_base.png")
    os.makedirs(os.path.dirname(out_glb), exist_ok=True)
    os.makedirs(os.path.dirname(out_tex), exist_ok=True)
    write_glb(out_glb, npos, nnrm, nfaces)
    tex.save(out_tex)
    print("%-18s raw verts %d tris %d -> game verts %d tris %d | glb %.1f KB tex %.1f KB" % (
        print_name, len(pos), len(faces), len(npos), len(nfaces),
        os.path.getsize(out_glb) / 1024.0, os.path.getsize(out_tex) / 1024.0
    ))


def main():
    parser = argparse.ArgumentParser(description="Build the Candy City upload characters.")
    parser.add_argument("--src-dir", default=".", help="folder with the uploaded .glb files")
    parser.add_argument("--only", default=None, help="build only this output name")
    args = parser.parse_args()
    for src_name, out_name, print_name in MODELS:
        if args.only and out_name != args.only:
            continue
        src = os.path.join(args.src_dir, src_name)
        if not os.path.exists(src):
            print("SKIP %s: %s is not in %s" % (print_name, src_name, args.src_dir))
            continue
        build(src, out_name, print_name)


if __name__ == "__main__":
    main()
