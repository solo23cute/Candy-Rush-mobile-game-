"""Build the Mallow Bunny for the game: one model with its own UV map and its own eyes.

The model has real texture places (TEXCOORD_0), so the game keeps the UVs of this model and
never guesses them. Each part of the model has its own square in a 3x3 UV atlas, so the whole UV
set can be seen in one picture and every part lies on its own colours.

The face is painted at the UV places of the head, so a skin that recolours the body keeps the
eyes: the game keeps dark pixels (light <= 0.14) and grey pixels (saturation <= 0.11), and the
eye is dark with a grey-white shine.

Output:
  app/src/main/assets/models/bunny.glb
  app/src/main/assets/textures/bunny_base.png
  out/bunny_uv_map.png      the whole UV set over the texture, for a look without a phone
  out/bunny_preview.png     a rough front render of the model
"""
import io
import json
import math
import struct

import numpy as np
from PIL import Image, ImageDraw

OUT_GLB = "app/src/main/assets/models/bunny.glb"
OUT_TEX = "app/src/main/assets/textures/bunny_base.png"
UV_PNG = "out/bunny_uv_map.png"
PREVIEW = "out/bunny_preview.png"
TEX = 1024          # the atlas; the game reads the model texture at 512 px
GAME_TEX = 512

CREAM = (255, 247, 232)
CREAM_EDGE = (243, 226, 205)
EAR_PINK = (255, 168, 196)
PAD_PINK = (255, 156, 186)
NOSE = (240, 128, 160)
EYE = (26, 20, 38)
SHINE = (255, 255, 255)

GRID = 3            # a 3x3 atlas: nine parts, one square each
MARGIN = 0.02       # a small gap around every square, so islands never touch


# ---------------------------------------------------------------- geometry
def ellipsoid(centre, radii, nu=40, nv=24):
    """A closed ellipsoid with a smooth normal and a UV square of its own (u right, v down)."""
    u = np.linspace(0.0, 1.0, nu, endpoint=False)
    v = np.linspace(0.0, 1.0, nv + 1)
    uu, vv = np.meshgrid(u, v)
    lon = (uu - 0.5) * 2.0 * math.pi           # around Y, 0 is the front (+Z)
    lat = (0.5 - vv) * math.pi                 # top to bottom
    dirs = np.stack(
        [np.cos(lat) * np.sin(lon), np.sin(lat), np.cos(lat) * np.cos(lon)], axis=-1
    ).reshape(-1, 3)
    centre = np.asarray(centre, dtype=np.float64)
    radii = np.asarray(radii, dtype=np.float64)
    pos = dirs * radii + centre
    nrm = dirs / radii
    nrm /= np.maximum(np.linalg.norm(nrm, axis=1, keepdims=True), 1e-9)
    uv = np.stack([uu.ravel(), vv.ravel()], axis=1)
    tris = []
    for j in range(nv):
        for i in range(nu):
            a = j * nu + i
            b = j * nu + (i + 1) % nu
            c = (j + 1) * nu + i
            d = (j + 1) * nu + (i + 1) % nu
            tris.append([a, c, b])
            tris.append([b, c, d])
    return pos.astype(np.float32), nrm.astype(np.float32), uv, np.asarray(tris, dtype=np.int64)


PARTS = [
    # name, centre, radii
    ("head", (0.00, 0.98, 0.02), (0.56, 0.50, 0.52)),
    ("ear_l", (-0.25, 1.62, 0.00), (0.15, 0.44, 0.12)),
    ("ear_r", (0.25, 1.62, 0.00), (0.15, 0.44, 0.12)),
    ("body", (0.00, 0.02, 0.00), (0.62, 0.68, 0.56)),
    ("arm_l", (-0.66, 0.18, 0.06), (0.16, 0.28, 0.16)),
    ("arm_r", (0.66, 0.18, 0.06), (0.16, 0.28, 0.16)),
    ("foot_l", (-0.31, -0.62, 0.16), (0.23, 0.16, 0.30)),
    ("foot_r", (0.31, -0.62, 0.16), (0.23, 0.16, 0.30)),
    ("tail", (0.00, -0.30, -0.56), (0.20, 0.20, 0.16)),
]

# The colour of each part, and the colour of its rim, so the parts read apart on the model.
PART_COLOUR = {
    "head": CREAM, "ear_l": CREAM_EDGE, "ear_r": CREAM_EDGE, "body": CREAM,
    "arm_l": CREAM_EDGE, "arm_r": CREAM_EDGE, "foot_l": CREAM_EDGE, "foot_r": CREAM_EDGE,
    "tail": CREAM,
}


def cell_of(index):
    """The square of one part in the atlas: (col, row)."""
    return index % GRID, index // GRID


def to_cell(uv, index):
    """Puts the part's own UV square into its cell of the atlas."""
    col, row = cell_of(index)
    size = 1.0 / GRID
    inner = size - 2 * MARGIN
    u = col * size + MARGIN + np.clip(uv[:, 0], 0.0, 1.0) * inner
    v = row * size + MARGIN + np.clip(uv[:, 1], 0.0, 1.0) * inner
    return np.stack([u, v], axis=1)


def build():
    pos, nrm, uvs, tris, cols = [], [], [], [], []
    parts_uv = []
    base = 0
    for i, (name, centre, radii) in enumerate(PARTS):
        p, n, uv, t = ellipsoid(centre, radii)
        mapped = to_cell(uv, i).astype(np.float32)
        pos.append(p)
        nrm.append(n)
        uvs.append(mapped)
        parts_uv.append(mapped)
        tris.append(t + base)
        c = np.tile(np.array(PART_COLOUR[name], dtype=np.float32), (len(p), 1))
        cols.append(c)
        base += len(p)
    return (
        np.concatenate(pos), np.concatenate(nrm), np.concatenate(uvs),
        np.concatenate(tris), np.concatenate(cols), base, parts_uv,
    )


def cell_uv_of_index(index):
    """The atlas square of one part, in texture pixels: (x0, y0, x1, y1)."""
    col, row = cell_of(index)
    size = TEX / GRID
    return col * size, row * size, (col + 1) * size, (row + 1) * size


def part_uv_points(name, local_uv):
    """The atlas pixel place of one point given in a part's own UV square."""
    index = [p[0] for p in PARTS].index(name)
    col, row = cell_of(index)
    size = 1.0 / GRID
    inner = size - 2 * MARGIN
    u = (col * size + MARGIN + local_uv[0] * inner) * (TEX - 1)
    v = (row * size + MARGIN + local_uv[1] * inner) * (TEX - 1)
    return u, v


# ---------------------------------------------------------------- texture
def bake(pos, uv, tris, cols):
    """Fills every UV island with the colour of its part, triangle by triangle."""
    px = uv[:, 0] * (TEX - 1)
    py = uv[:, 1] * (TEX - 1)
    tex = np.zeros((TEX, TEX, 3), dtype=np.float32)
    seen = np.zeros((TEX, TEX), dtype=bool)
    for t in tris:
        x, y = px[t], py[t]
        x0, x1 = int(np.floor(x.min())), int(np.ceil(x.max())) + 1
        y0, y1 = int(np.floor(y.min())), int(np.ceil(y.max())) + 1
        x0, x1 = max(x0, 0), min(x1, TEX)
        y0, y1 = max(y0, 0), min(y1, TEX)
        if x1 <= x0 or y1 <= y0:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        ax, ay = x[1] - x[0], y[1] - y[0]
        bx, by = x[2] - x[0], y[2] - y[0]
        den = ax * by - ay * bx
        if abs(den) < 1e-9:
            continue
        w1 = ((gx - x[0]) * by - (gy - y[0]) * bx) / den
        w2 = (ax * (gy - y[0]) - ay * (gx - x[0])) / den
        w0 = 1.0 - w1 - w2
        inside = (w0 >= -0.02) & (w1 >= -0.02) & (w2 >= -0.02)
        if not inside.any():
            continue
        c = (w0[inside, None] * cols[t[0]] + w1[inside, None] * cols[t[1]]
             + w2[inside, None] * cols[t[2]])
        sy = gy[inside].astype(int)
        sx = gx[inside].astype(int)
        tex[sy, sx] = np.clip(c, 0, 255)
        seen[sy, sx] = True
    # Close the small gaps between the triangles of one island.
    for _ in range(3):
        grow = seen.copy()
        acc = tex.copy()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            src_seen = np.roll(np.roll(seen, dy, 0), dx, 1)
            src_col = np.roll(np.roll(tex, dy, 0), dx, 1)
            good = src_seen & ~grow
            acc[good] = src_col[good]
            grow |= good
        tex, seen = acc, grow
    # The empty part of the atlas takes the body colour. A grey fill would count as an eye under
    # the whole-body eye rule (saturation <= 0.11), and the mask would keep it instead of painting.
    tex[~seen] = np.array(CREAM_EDGE, dtype=np.float32)
    return Image.fromarray(np.clip(tex, 0, 255).astype(np.uint8)), seen


def draw_face(img):
    """Paints the eyes, the nose, the inner ears and the paw pads inside their own islands."""
    d = ImageDraw.Draw(img)
    k = TEX / 1024.0
    # Two eyes on the front of the head. The head square looks at +Z at u = 0.5.
    for side in (-1, 1):
        ex, ey = part_uv_points("head", (0.5 + side * 0.085, 0.46))
        d.ellipse([ex - 16 * k, ey - 22 * k, ex + 16 * k, ey + 22 * k], fill=EYE)
        # The white shine sits up and to the left of the middle.
        d.ellipse([ex - 10 * k, ey - 17 * k, ex + 1 * k, ey - 5 * k], fill=SHINE)
    # A small nose under the eyes.
    nx, ny = part_uv_points("head", (0.5, 0.545))
    d.ellipse([nx - 12 * k, ny - 7 * k, nx + 12 * k, ny + 7 * k], fill=NOSE)
    # The inner ear is a long pink patch on the front of each ear, kept inside its square.
    for ear in ("ear_l", "ear_r"):
        ex, ey = part_uv_points(ear, (0.5, 0.5))
        w, h = 0.055 * TEX / GRID, 0.33 * TEX / GRID
        d.ellipse([ex - w, ey - h, ex + w, ey + h], fill=EAR_PINK)
    # A pink pad on the front of each foot.
    for foot in ("foot_l", "foot_r"):
        fx, fy = part_uv_points(foot, (0.5, 0.55))
        w, h = 0.20 * TEX / GRID, 0.13 * TEX / GRID
        d.ellipse([fx - w, fy - h, fx + w, fy + h], fill=PAD_PINK)
    return img


# ---------------------------------------------------------------- files
def write_glb(path, pos, nrm, uvs, idx):
    pos = np.asarray(pos, dtype=np.float32)
    nrm = np.asarray(nrm, dtype=np.float32)
    uvs = np.asarray(uvs, dtype=np.float32)
    idx = np.asarray(idx, dtype=np.uint32).reshape(-1)
    parts = [pos.tobytes(), nrm.tobytes(), uvs.tobytes(), idx.tobytes()]
    off = 0
    views = []
    for i, body in enumerate(parts):
        views.append({"buffer": 0, "byteOffset": off, "byteLength": len(body),
                      "target": 34963 if i == 3 else 34962})
        off += len(body)
    pad = (-off) % 4
    blob = b"".join(parts) + b"\x00" * pad
    gltf = {
        "asset": {"version": "2.0", "generator": "Candy Rush bunny builder"},
        "scene": 0,
        "scenes": [{"nodes": [0]}],
        "nodes": [{"mesh": 0}],
        "meshes": [{"primitives": [{
            "attributes": {"POSITION": 0, "NORMAL": 1, "TEXCOORD_0": 2},
            "indices": 3, "material": 0,
        }]}],
        "materials": [{"pbrMetallicRoughness": {
            "baseColorFactor": [1, 1, 1, 1], "metallicFactor": 0.0, "roughnessFactor": 0.6,
        }, "doubleSided": False}],
        "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": len(pos), "type": "VEC3",
             "min": pos.min(axis=0).tolist(), "max": pos.max(axis=0).tolist()},
            {"bufferView": 1, "componentType": 5126, "count": len(nrm), "type": "VEC3"},
            {"bufferView": 2, "componentType": 5126, "count": len(uvs), "type": "VEC2"},
            {"bufferView": 3, "componentType": 5125, "count": len(idx), "type": "SCALAR"},
        ],
        "bufferViews": views,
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


def uv_map_png(tex, uv, idx, path):
    """The whole UV set: every UV triangle drawn over the texture, plus the island squares."""
    img = tex.copy().convert("RGB")
    d = ImageDraw.Draw(img)
    px = uv[:, 0] * (TEX - 1)
    py = uv[:, 1] * (TEX - 1)
    step = max(len(idx) // 6000, 1)
    for t in idx[::step]:
        d.line([(px[t[0]], py[t[0]]), (px[t[1]], py[t[1]])], fill=(120, 230, 255), width=1)
        d.line([(px[t[1]], py[t[1]]), (px[t[2]], py[t[2]])], fill=(120, 230, 255), width=1)
        d.line([(px[t[2]], py[t[2]]), (px[t[0]], py[t[0]])], fill=(120, 230, 255), width=1)
    size = TEX / GRID
    for i, (name, _c, _r) in enumerate(PARTS):
        x0, y0, x1, y1 = cell_uv_of_index(i)
        d.rectangle([x0, y0, x1 - 1, y1 - 1], outline=(255, 255, 255), width=3)
        d.text((x0 + 8, y0 + 6), name, fill=(255, 235, 120))
    img.save(path)
    return path


def preview_png(tex, pos, nrm, uv, idx, path, size=(420, 520)):
    """A rough front render, so the model can be seen without a phone."""
    W, H = size
    lo, hi = pos.min(axis=0), pos.max(axis=0)
    centre = (lo + hi) * 0.5
    scale = 1.0 / float(max(hi - lo))
    p = (pos - centre) * scale
    dist, fit = 1.55, 1.0
    z = dist - p[:, 2]
    sx = W / 2 + fit * min(W, H) * p[:, 0] / z
    sy = H / 2 - fit * min(W, H) * (p[:, 1] + 0.02) / z
    tex = tex.resize((GAME_TEX, GAME_TEX), Image.LANCZOS)
    arr = np.asarray(tex, dtype=np.float32)
    zbuf = np.full((H, W), 1e9, dtype=np.float32)
    out = np.zeros((H, W, 3), dtype=np.float32)
    light = np.array([0.35, 0.55, 0.75]) / np.linalg.norm([0.35, 0.55, 0.75])
    for t in idx:
        a, b, c = t
        x0 = max(int(min(sx[a], sx[b], sx[c])), 0)
        x1 = min(int(max(sx[a], sx[b], sx[c])) + 1, W)
        y0 = max(int(min(sy[a], sy[b], sy[c])), 0)
        y1 = min(int(max(sy[a], sy[b], sy[c])) + 1, H)
        if x0 >= x1 or y0 >= y1:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        den = ((sy[b] - sy[c]) * (sx[a] - sx[c]) + (sx[c] - sx[b]) * (sy[a] - sy[c]))
        if abs(den) < 1e-9:
            continue
        w0 = ((sy[b] - sy[c]) * (gx - sx[c]) + (sx[c] - sx[b]) * (gy - sy[c])) / den
        w1 = ((sy[c] - sy[a]) * (gx - sx[c]) + (sx[a] - sx[c]) * (gy - sy[c])) / den
        w2 = 1 - w0 - w1
        inside = (w0 >= 0) & (w1 >= 0) & (w2 >= 0)
        if not inside.any():
            continue
        inv = w0 / z[a] + w1 / z[b] + w2 / z[c]
        dep = 1.0 / np.maximum(inv, 1e-9)
        sub = zbuf[y0:y1, x0:x1]
        better = inside & (dep < sub)
        if not better.any():
            continue
        sub[better] = dep[better]
        iw = 1.0 / np.maximum(inv, 1e-9)
        wu, wv, ww = w0 / z[a] * iw, w1 / z[b] * iw, w2 / z[c] * iw
        u = wu * uv[a, 0] + wv * uv[b, 0] + ww * uv[c, 0]
        v = wu * uv[a, 1] + wv * uv[b, 1] + ww * uv[c, 1]
        tx = np.clip((np.mod(u, 1.0) * (GAME_TEX - 1)).astype(int), 0, GAME_TEX - 1)
        ty = np.clip((np.mod(v, 1.0) * (GAME_TEX - 1)).astype(int), 0, GAME_TEX - 1)
        col = arr[ty, tx]
        nv = (wu[..., None] * nrm[a] + wv[..., None] * nrm[b] + ww[..., None] * nrm[c])
        nv /= np.maximum(np.linalg.norm(nv, axis=-1, keepdims=True), 1e-6)
        lam = np.clip((nv * light).sum(-1), 0, 1)
        lit = np.clip(col * (0.45 + 0.62 * lam)[..., None], 0, 255)
        region = out[y0:y1, x0:x1]
        region[better] = lit[better]
        out[y0:y1, x0:x1] = region
    Image.fromarray(out.astype(np.uint8)).save(path)
    return path


def main():
    pos, nrm, uv, idx, cols, verts, parts_uv = build()
    print("verts", len(pos), "tris", len(idx))

    # Every part must own its square: its UVs stay inside it, away from the other squares.
    size = 1.0 / GRID
    for i in range(len(PARTS)):
        col, row = cell_of(i)
        ux0, ux1 = col * size, (col + 1) * size
        vy0, vy1 = row * size, (row + 1) * size
        mine = parts_uv[i]
        inside = bool(
            (mine[:, 0] >= ux0).all() and (mine[:, 0] <= ux1).all()
            and (mine[:, 1] >= vy0).all() and (mine[:, 1] <= vy1).all()
        )
        if not inside:
            raise SystemExit("STOP: part %s leaves its UV square." % PARTS[i][0])
        print("part %-7s uv square %d: %d vertices, u %.3f..%.3f v %.3f..%.3f"
              % (PARTS[i][0], i, len(mine), mine[:, 0].min(), mine[:, 0].max(),
                 mine[:, 1].min(), mine[:, 1].max()))
    if uv.min() < 0 or uv.max() > 1:
        raise SystemExit("STOP: a UV is outside the 0..1 atlas.")

    tex, seen = bake(pos, uv, idx, cols)
    tex = draw_face(tex)
    print("texels painted", int(seen.sum()), "of", TEX * TEX)
    tex.save(OUT_TEX)
    write_glb(OUT_GLB, pos, nrm, uv, idx)
    print("wrote", OUT_TEX, "and", OUT_GLB)
    print("wrote", uv_map_png(tex, uv, idx, UV_PNG))
    print("wrote", preview_png(tex, pos, nrm, uv, idx, PREVIEW))


if __name__ == "__main__":
    main()
