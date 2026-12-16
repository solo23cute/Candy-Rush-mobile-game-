"""Build the penguin for the game: decimate the heavy mesh, bake its base texture.

The game maps a model with no texture places with a wrap-around UV:
  u = atan2(x, z) / 2*pi + 0.5          v = 0.5 - clamp(y * 0.25, -0.45, 0.45)
This tool paints the texture in that same space, from the shape of the model, so
the face, the belly, the beak and the eyes land in the right place. The skin sheets
and the UV skin sheet are made by tools/skin_mode_render.py and
 tools/penguin_uv_skin_render.py.
"""
import io
import json
import math
import os
import struct
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw

SRC = "penguin.glb"
OUT_GLB = "app/src/main/assets/models/penguin.glb"
OUT_TEX = "app/src/main/assets/textures/penguin_base.png"
# The game reads a model texture at 512 px, so more here would be lost.
TEX = 512

# The penguin is the one model that paints its whole body under a skin ("onlyEyes" in the game).
# The game keeps a pixel as an eye when it is grey or very dark, so only EYE and SHINE stay:
# the cream, the beak and the feet all take the colour of a skin.
BODY = (58, 38, 71)
CREAM = (255, 247, 230)
BEAK = (240, 138, 90)
FOOT = (233, 130, 88)
EYE = (18, 14, 32)
# Layout from the reference picture, as parts of the body height (top 0.935, bottom -0.957):
# the face patch top sits 16% down, the eyes 31% down, the beak 36% down.
FACE_TOP = 0.63
EYE_Y = 0.35
BEAK_Y = 0.25
EYE_X = 0.33
SHINE = (255, 255, 255)


def stop(message):
    print("STOP: " + message)
    raise SystemExit(1)


def ensure_source(path=SRC):
    """The upload is the only input. Without it there is nothing to build."""
    if not os.path.exists(path):
        stop(
            "%s is not in the project folder. Put the penguin model there (the same file name), "
            "then run this tool again. The game files in %s and %s are kept as they are."
            % (path, OUT_GLB, OUT_TEX)
        )
    if os.path.getsize(path) == 0:
        stop("%s is empty. Put the penguin model in it again." % path)


def ensure_dracopy():
    """The upload is Draco packed. DracoPy reads it; install it if it is missing."""
    try:
        import DracoPy  # noqa: F401
        return
    except ImportError:
        pass
    print("DracoPy is missing. Installing it for this Python: " + sys.executable)
    done = subprocess.run(
        [sys.executable, "-m", "pip", "install", "--quiet", "DracoPy"],
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True
    )
    if done.returncode != 0:
        stop(
            "DracoPy could not be installed. Run this by hand and try again:\n"
            "  %s -m pip install DracoPy" % sys.executable
        )


def load(path):
    d = open(path, "rb").read()
    off, js, binc = 12, None, None
    while off < len(d):
        cl, ct = struct.unpack_from("<II", d, off)
        off += 8
        body = d[off:off + cl]
        if ct == 0x4E4F534A:
            js = json.loads(body)
        elif ct == 0x004E4942:
            binc = body
        off += cl
    prim = js["meshes"][0]["primitives"][0]
    if "KHR_draco_mesh_compression" not in prim.get("extensions", {}):
        stop("%s is not Draco packed. This tool reads the Draco upload only." % path)
    bvs = js["bufferViews"]
    import DracoPy
    bv = bvs[prim["extensions"]["KHR_draco_mesh_compression"]["bufferView"]]
    start = bv.get("byteOffset", 0)
    mesh = DracoPy.decode(binc[start:start + bv["byteLength"]])
    pos = np.asarray(mesh.points, dtype=np.float32).reshape(-1, 3)
    nrm = np.asarray(mesh.normals, dtype=np.float32).reshape(-1, 3)
    faces = np.asarray(mesh.faces, dtype=np.int64).reshape(-1, 3)
    if nrm.shape[0] != pos.shape[0]:
        nrm = np.zeros_like(pos)
        nrm[:, 1] = 1.0
    return pos, nrm, faces


def decimate(pos, nrm, idx, grid=110):
    lo, hi = pos.min(axis=0), pos.max(axis=0)
    span = np.maximum(hi - lo, 1e-6)
    cell = np.minimum(((pos - lo) / span * grid).astype(np.int32), grid - 1)
    key = (cell[:, 0] * grid + cell[:, 1]) * grid + cell[:, 2]
    uniq, inv = np.unique(key, return_inverse=True)
    count = np.bincount(inv).astype(np.float32)
    npos = np.zeros((len(uniq), 3))
    nnrm = np.zeros((len(uniq), 3))
    np.add.at(npos, inv, pos)
    np.add.at(nnrm, inv, nrm)
    npos = (npos / count[:, None]).astype(np.float32)
    nnrm = (nnrm / count[:, None]).astype(np.float32)
    t = inv[idx]
    keep = (t[:, 0] != t[:, 1]) & (t[:, 1] != t[:, 2]) & (t[:, 0] != t[:, 2])
    return npos, nnrm, t[keep]


def uv_of(pos):
    u = np.arctan2(pos[:, 0], pos[:, 2]) / (2 * math.pi) + 0.5
    v = 0.5 - np.clip(pos[:, 1] * 0.25, -0.45, 0.45)
    return u, v


def eye_centres(pos):
    """The eye places on the front of the face: the surface points nearest the layout targets.

    The targets are fractions of the model (EYE_X, EYE_Y), so the eyes stay on the model shape.
    """
    centres = []
    front = pos[:, 2] > 0.28
    for side in (1, -1):
        target = np.array([side * EYE_X, EYE_Y])
        d = (pos[:, 0] - target[0]) ** 2 + (pos[:, 1] - target[1]) ** 2
        d[~front] = np.inf
        c = pos[int(np.argmin(d))].copy()
        # The eye sits on the surface, a little above the middle of its patch.
        c[1] += 0.02
        centres.append(c)
    return centres


def beak_place(pos):
    """The beak place: the front surface point at the middle of the face, at BEAK_Y."""
    d = pos[:, 0] ** 2 + (pos[:, 1] - BEAK_Y) ** 2
    d[pos[:, 2] < 0.4] = np.inf
    return pos[int(np.argmin(d))]


def vertex_colour(pos):
    x, y, z = pos[:, 0], pos[:, 1], pos[:, 2]
    col = np.tile(np.array(BODY, dtype=np.float32), (len(pos), 1))
    # The cream face and the cream belly are the front of the model.
    front = z > 0.18
    # Reference layout: the white face patch ends at FACE_TOP, so the head above it is dark.
    face = front & (y > -0.02) & (y <= FACE_TOP) & (np.abs(x) < 0.66)
    belly = front & (y <= -0.02) & (np.abs(x) < 0.66)
    col[face] = CREAM
    col[belly] = CREAM
    # The feet are the flat parts below the body.
    feet = (y < -0.70) & (z > 0.10)
    col[feet] = FOOT
    return col


def draw_face(img, pos, centres):
    """Draw the beak and the two eyes in the texture, at the model UV places.

    The sizes are a part of the texture, so the face is the same at any size.
    """
    d = ImageDraw.Draw(img)
    k = TEX / 1024.0
    tip = beak_place(pos)
    u, v = uv_of(np.array([tip]))
    bx, by = u[0] * (TEX - 1), v[0] * (TEX - 1)
    d.ellipse([bx - 26 * k, by - 34 * k, bx + 26 * k, by + 34 * k], fill=BEAK)
    u, v = uv_of(np.array(centres))
    for i in range(len(centres)):
        cx, cy = u[i] * (TEX - 1), v[i] * (TEX - 1)
        d.ellipse([cx - 23 * k, cy - 28 * k, cx + 23 * k, cy + 28 * k], fill=EYE)
        d.ellipse([cx - 15 * k, cy - 22 * k, cx + 1 * k, cy - 8 * k], fill=SHINE)
    return img


def bake(pos, col, idx):
    """Fill the texture by drawing every triangle into the wrap-around UV space."""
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
    # Close the small gaps between triangles with the nearest painted colour.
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
    # The rest of the picture is not on the model. Paint it with the body colour, so the texture
    # has no black holes and a check can count the body without guessing.
    tex[~seen] = np.array(BODY, dtype=np.float32)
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
        "asset": {"version": "2.0", "generator": "Candy Rush penguin builder"},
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


def main():
    ensure_source()
    ensure_dracopy()
    pos, nrm, idx = load(SRC)
    print("raw", pos.shape, "tris", len(idx))
    npos, nnrm, nidx = decimate(pos, nrm, idx)
    print("decimated", npos.shape, "tris", len(nidx))
    centres = eye_centres(npos)
    print("eyes", [np.round(c, 3).tolist() for c in centres])
    col = vertex_colour(npos)
    tex = bake(npos, col, nidx)
    tex = draw_face(tex, npos, centres)
    tex.save(OUT_TEX)
    write_glb(OUT_GLB, npos, nnrm, nidx)
    print("wrote", OUT_TEX, "and", OUT_GLB)


if __name__ == "__main__":
    main()
