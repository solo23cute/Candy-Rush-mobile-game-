"""ROUGH PREVIEW: draw the built-in models with each skin mode and strength.

Every number that decides a skin comes from the game code, not from this file:
the eye rule (TexturePainter.isFeaturePixel), the bright cut (TexturePainter.eyeMask),
the palette (GameCatalog.MAKER_SKINS), the mode names (GameCatalog.RecolorMode) and
the eye place of the fluffy (GltfMeshLoader.FACE_EYE_*). The tool reads them from the
Kotlin files and stops when one is missing, so it can never use an old value.

This is still a rough preview, not the game: the light, the camera, the view angle and
the texture filtering are this tool's own, so a colour can look a little different on a
phone. The colour maths of TexturePainter.recolorMakerBitmap is written again here in
Python, because the game code needs Android to run.
Output: one sheet per model in out/.
"""
import io
import json
import math
import re
import struct

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ASSETS = "app/src/main/assets/"
ROOT = "app/src/main/java/com/example/"
OUT = "out/"

# The palette to show. Every hue, saturation and light value comes from the game code.
SKIN_ID = "berry"
STRENGTHS = [(0.75, "Light"), (1.00, "Normal"), (1.50, "Max")]


def _read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def _find(pattern, text, what, flags=0):
    m = re.search(pattern, text, flags)
    if not m:
        raise SystemExit(
            "STOP: %s was not found in the game code, so this preview could show "
            "something the game will not do." % what
        )
    return m


def _body(text, signature, what):
    """The code of one Kotlin function, so a rule is read from that function only."""
    start = _find(re.escape(signature), text, what).end()
    end = text.find("\n    }", start)
    if end < 0:
        raise SystemExit("STOP: the end of %s was not found." % what)
    return text[start:end]


def game_rules():
    """Read the colour and eye rules from the Kotlin code that the game runs."""
    painter = _read(ROOT + "graphics/TexturePainter.kt")
    catalog = _read(ROOT + "data/GameCatalog.kt")
    loader = _read(ROOT + "graphics/GltfMeshLoader.kt")

    eye_body = _body(
        painter, "internal fun isFeaturePixel(c: Int, hsl: FloatArray): Boolean {",
        "TexturePainter.isFeaturePixel"
    )
    m = _find(
        r"hsl\[1\] <= ([\d.]+)f \|\| hsl\[2\] <= ([\d.]+)f \|\| hsl\[2\] >= ([\d.]+)f",
        eye_body, "the eye rule of TexturePainter.isFeaturePixel"
    )
    eye_max_sat, eye_max_dark, eye_min_bright = (float(g) for g in m.groups())

    feature_sample = int(_find(r"const val FEATURE_SAMPLE = (\d+)", painter,
                               "FEATURE_SAMPLE").group(1))
    only_body = _body(
        painter, "internal fun isEyeOnlyPixel(c: Int, hsl: FloatArray): Boolean {",
        "TexturePainter.isEyeOnlyPixel"
    )
    m = _find(r"return hsl\[1\] <= ([\d.]+)f \|\| hsl\[2\] <= ([\d.]+)f",
              only_body, "the eye-only rule of TexturePainter.isEyeOnlyPixel")
    eye_only_sat, eye_only_dark = (float(g) for g in m.groups())

    mask_body = _body(
        painter, "fun eyeMask(source: Bitmap, size: Int, onlyEyes: Boolean = false): IntArray {",
        "TexturePainter.eyeMask"
    )
    m = _find(r"brightCut = max\(([\d.]+)f, medianLight\(hiPixels\) \+ ([\d.]+)f\)",
              mask_body, "the bright cut of TexturePainter.eyeMask")
    bright_floor, bright_margin = float(m.group(1)), float(m.group(2))

    palettes = {}
    for mm in re.finditer(
        r'MakerSkinDef\("(\w+)", "([^"]+)", ([\d.]+)f, ([\d.]+)f, ([\d.]+)f'
        r'(, original = true)?(, rainbow = true)?\)', catalog
    ):
        palettes[mm.group(1)] = dict(
            name=mm.group(2),
            hue=float(mm.group(3)),
            sat=float(mm.group(4)),
            light=float(mm.group(5)),
            original=bool(mm.group(6)),
            rainbow=bool(mm.group(7)),
        )
    if SKIN_ID not in palettes:
        raise SystemExit("STOP: the palette %r is not in GameCatalog.MAKER_SKINS." % SKIN_ID)

    modes = [mm.group(1) for mm in re.finditer(r'(FUR|TINT|DUOTONE)\("[^"]+"\)', catalog)]
    if not modes:
        raise SystemExit("STOP: GameCatalog.RecolorMode was not found.")

    face_height = float(_find(r"const val FACE_EYE_HEIGHT = (-?[\d.]+)f", loader,
                              "FACE_EYE_HEIGHT").group(1))
    face_spread = float(_find(r"const val FACE_EYE_SPREAD = ([\d.]+)f", loader,
                              "FACE_EYE_SPREAD").group(1))
    normal_body = _body(loader, "fun normalizeHeroMesh(", "GltfMeshLoader.normalizeHeroMesh")
    eye_radius = float(_find(r"faceEyes\(mesh, maxDim \* ([\d.]+)f", normal_body,
                             "the eye radius of GltfMeshLoader").group(1))

    face_body = _body(loader, "fun faceEyes(", "GltfMeshLoader.faceEyes")
    face_nz_min = float(_find(r"if \(nz < ([\d.]+)f\) continue", face_body,
                              "the front rule of faceEyes").group(1))
    m = _find(
        r"val score = \(dx \* dx \+ dy \* dy\) \* ([\d.]+)f - ([\d.]+)f \* z - ([\d.]+)f \* nz",
        face_body, "the eye place score of GltfMeshLoader.faceEyes"
    )
    face_w_xy, face_w_z, face_w_nz = (float(g) for g in m.groups())

    return dict(
        eye_max_sat=eye_max_sat, eye_max_dark=eye_max_dark, eye_min_bright=eye_min_bright,
        eye_only_sat=eye_only_sat, eye_only_dark=eye_only_dark,
        feature_sample=feature_sample, bright_floor=bright_floor, bright_margin=bright_margin,
        palette=palettes[SKIN_ID], modes=modes,
        face_height=face_height, face_spread=face_spread, eye_radius=eye_radius,
        face_nz_min=face_nz_min, face_w_xy=face_w_xy, face_w_z=face_w_z, face_w_nz=face_w_nz,
    )


RULES = game_rules()
MODES = RULES["modes"]
PALETTE = RULES["palette"]
HUE, SAT_MULT, LIGHT_MULT = PALETTE["hue"], PALETTE["sat"], PALETTE["light"]

TILE = (230, 250)      # size of one picture
FIT = 0.80             # part of the tile the model fills
DIST = 2.6             # camera distance, in model units after normalising


# ---------------------------------------------------------------- model loading
def load_glb(path):
    data = open(path, "rb").read()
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
    acc, bvs = js["accessors"], js["bufferViews"]
    prim = js["meshes"][0]["primitives"][0]
    att = prim["attributes"]

    def read(idx, ncomp):
        a = acc[idx]
        bv = bvs[a["bufferView"]]
        base = bv.get("byteOffset", 0) + a.get("byteOffset", 0)
        stride = bv.get("byteStride", 4 * ncomp)
        out = np.empty((a["count"], ncomp), dtype=np.float32)
        for i in range(a["count"]):
            out[i] = struct.unpack_from("<" + "f" * ncomp, binc, base + i * stride)
        return out

    pos = read(att["POSITION"], 3)
    nrm = read(att["NORMAL"], 3)
    uv = read(att["TEXCOORD_0"], 2) if "TEXCOORD_0" in att else None
    ia = acc[prim["indices"]]
    bv = bvs[ia["bufferView"]]
    base = bv.get("byteOffset", 0) + ia.get("byteOffset", 0)
    idx = np.frombuffer(
        binc,
        dtype=np.uint16 if ia["componentType"] == 5123 else np.uint32,
        count=ia["count"], offset=base,
    ).reshape(-1, 3)
    img = None
    if js.get("images"):
        ibv = bvs[js["images"][0]["bufferView"]]
        start = ibv.get("byteOffset", 0)
        img = Image.open(io.BytesIO(binc[start:start + ibv["byteLength"]])).convert("RGB")
    return pos, nrm, uv, idx, img


def normalize(pos, nrm):
    """Put the model in the middle of the view and make its longest side 1 unit."""
    lo, hi = pos.min(axis=0), pos.max(axis=0)
    centre = (lo + hi) * 0.5
    dim = float(max(hi - lo))
    scale = 1.0 / max(dim, 1e-6)
    return (pos - centre) * scale, nrm, centre, dim


def cylindrical_uv(pos):
    """The UV that GltfMeshLoader builds for a model with no texture places."""
    u = np.arctan2(pos[:, 0], pos[:, 2]) / (2 * math.pi) + 0.5
    v = 0.5 - np.clip(pos[:, 1] * 0.25, -0.45, 0.45)
    return np.stack([u, v], axis=1)


def face_eyes_with_normals(pos, nrm, radius, height=None):
    """GltfMeshLoader.faceEyes: two eyes in the middle of the face, mirrored."""
    if height is None:
        height = RULES["face_height"]
    lo, hi = pos.min(axis=0), pos.max(axis=0)
    cx, cy = (lo[0] + hi[0]) * 0.5, (lo[1] + hi[1]) * 0.5
    r = float(max(hi - lo)) * 0.5
    target_x = cx + RULES["face_spread"] * r
    target_y = cy + height * r
    best = None
    best_score = 1e9
    for i in range(len(pos)):
        x, y, z = pos[i]
        nx, ny, nz = nrm[i]
        if nz < RULES["face_nz_min"]:
            continue
        score = (
            ((x - target_x) ** 2 + (y - target_y) ** 2) * RULES["face_w_xy"]
            - RULES["face_w_z"] * z
            - RULES["face_w_nz"] * nz
        )
        if score < best_score:
            best_score = score
            nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
            best = (x, y, z, nx / nl, ny / nl, nz / nl)
    if best is None:
        return []
    x, y, z, nx, ny, nz = best
    return [
        (-x + 2 * cx, y, z, -nx, ny, nz, radius),
        (x, y, z, nx, ny, nz, radius),
    ]


# ---------------------------------------------------------------- texture maths
def rgb_to_hsl(rgb):
    f = rgb / 255.0
    mx = f.max(axis=-1)
    mn = f.min(axis=-1)
    l = (mx + mn) * 0.5
    d = mx - mn
    s = np.where(l > 0.5, d / np.maximum(2 - mx - mn, 1e-6), d / np.maximum(mx + mn, 1e-6))
    s = np.where(d == 0, 0.0, s)
    r, g, b = f[..., 0], f[..., 1], f[..., 2]
    dd = np.where(d == 0, 1, d)
    h = np.where(mx == r, (g - b) / dd + np.where(g < b, 6.0, 0.0),
                 np.where(mx == g, (b - r) / dd + 2.0, (r - g) / dd + 4.0)) / 6.0
    h = np.where(d == 0, 0.0, h)
    return h, s, l


def hue2rgb(p, q, t):
    t = np.mod(t, 1.0)
    return np.where(t < 1 / 6, p + (q - p) * 6 * t,
                    np.where(t < 1 / 2, q,
                             np.where(t < 2 / 3, p + (q - p) * (2 / 3 - t) * 6, p)))


def hsl_to_rgb(h, s, l):
    q = np.where(l < 0.5, l * (1 + s), l + s - l * s)
    p = 2 * l - q
    r = hue2rgb(p, q, h + 1 / 3)
    g = hue2rgb(p, q, h)
    b = hue2rgb(p, q, h - 1 / 3)
    flat = s == 0
    r = np.where(flat, l, r)
    g = np.where(flat, l, g)
    b = np.where(flat, l, b)
    return np.clip(np.round(np.stack([r, g, b], axis=-1) * 255.0), 0, 255)


def eye_mask(rgb, only_eyes=False):
    """TexturePainter.eyeMask: eye, mouth and bright pixels keep their own colour.

    A whole-body model (the penguin) keeps only its dark eyes and the grey shine in them, so a
    cream face takes the skin colour.
    """
    _, s, l = rgb_to_hsl(rgb)
    if only_eyes:
        return (s <= RULES["eye_only_sat"]) | (l <= RULES["eye_only_dark"])
    feat = (
        (s <= RULES["eye_max_sat"])
        | (l <= RULES["eye_max_dark"])
        | (l >= RULES["eye_min_bright"])
    )
    buckets = np.bincount(np.clip((l * 63).astype(int), 0, 63).ravel(), minlength=64)
    n = buckets.sum()
    med = ((np.argmax(np.cumsum(buckets) * 2 >= n) + 0.5) / 64.0) if n else 0.5
    # On a pale texture the fur is bright, so the bright mark moves up to the cut: only pixels
    # brighter than the fur count as eyes, and the body takes the skin.
    cut = max(RULES["bright_floor"], med + RULES["bright_margin"])
    return feat & ((l < RULES["eye_min_bright"]) | (l >= cut))


def recolor(rgb, mode, strength, keep, only_eyes=False):
    """Copy of TexturePainter.recolorMakerBitmap for one palette and one strength."""
    h, s, l = rgb_to_hsl(rgb)
    # A whole-body model takes the light of the skin, not the light of its own cream belly.
    body_mean = 0.5
    skin_light = 0.5
    if only_eyes:
        body = ~keep
        body_mean = float(min(max(l[body].mean() if body.any() else 0.5, 0.05), 0.95))
        skin_light = float(min(max(0.55 * LIGHT_MULT, 0.30), 0.85))
    px = np.arange(rgb.shape[1])[None, :].repeat(rgb.shape[0], 0) / rgb.shape[1]
    py = np.arange(rgb.shape[0])[:, None].repeat(rgb.shape[1], 1) / rgb.shape[0]
    hue = ((px * 0.85 + py * 0.45) % 1.0) if PALETTE["rainbow"] else np.full_like(h, HUE)
    blend = min(1.0, strength)
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    if mode == "FUR":
        ns = np.clip(s * SAT_MULT * strength, 0, 0.95)
        nl = (np.clip(skin_light + 0.10 * (l - body_mean), 0.06, 0.92) if only_eyes
              else np.clip(l * LIGHT_MULT, 0.06, 0.92))
        out = hsl_to_rgb(hue, ns, nl)
    elif mode == "TINT":
        target = 0.35 if PALETTE["light"] < 0.5 else np.minimum(
            0.92, np.maximum(0.55, s * 1.15) * (SAT_MULT / 1.25))
        ns = np.clip(target * strength, 0, 0.98)
        nl = (np.clip(skin_light + 0.10 * (l - body_mean), 0.05, 0.94) if only_eyes
              else np.clip(l * LIGHT_MULT, 0.05, 0.94))
        t = hsl_to_rgb(hue, ns, nl)
        out = np.stack([r * (1 - blend) + t[..., 0] * blend,
                        g * (1 - blend) + t[..., 1] * blend,
                        b * (1 - blend) + t[..., 2] * blend], axis=-1)
    else:
        tone = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        ds = 0.38 if PALETTE["light"] < 0.5 else 0.86
        dl = (np.clip(skin_light + 0.10 * (l - body_mean), 0.08, 0.92) if only_eyes
              else np.clip((0.12 + tone * 0.76) * LIGHT_MULT, 0.06, 0.92))
        out = hsl_to_rgb(hue, np.full_like(s, min(0.98, ds * strength), dtype=np.float32), dl)
    return np.clip(np.round(np.where(keep[..., None], rgb, out)), 0, 255)


# ---------------------------------------------------------------- rasterizer
def project(pos, size):
    W, H = size
    fpix = FIT * min(W, H) * DIST          # keeps the model the same size on every tile
    z = DIST - pos[:, 2]
    sx = W / 2 + fpix * pos[:, 0] / z
    sy = H / 2 - fpix * (pos[:, 1] + 0.04) / z
    return sx, sy, z, fpix


def rasterize(pos, nrm, uv, idx, size):
    """Front view. Gives the texture place, normal and depth of every pixel of the model."""
    W, H = size
    sx, sy, z, _ = project(pos, size)
    zbuf = np.full((H, W), 1e9, dtype=np.float32)
    uvm = np.zeros((H, W, 2), dtype=np.float32)
    nrm_m = np.zeros((H, W, 3), dtype=np.float32)
    for t in idx:
        a, b, c = t
        x0 = max(int(min(sx[a], sx[b], sx[c])), 0)
        x1 = min(int(max(sx[a], sx[b], sx[c])) + 1, W)
        y0 = max(int(min(sy[a], sy[b], sy[c])), 0)
        y1 = min(int(max(sy[a], sy[b], sy[c])) + 1, H)
        if x0 >= x1 or y0 >= y1:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        ax, ay, bx, by, cx_, cy_ = sx[a], sy[a], sx[b], sy[b], sx[c], sy[c]
        den = (by - cy_) * (ax - cx_) + (cx_ - bx) * (ay - cy_)
        if abs(den) < 1e-9:
            continue
        w0 = ((by - cy_) * (gx - cx_) + (cx_ - bx) * (gy - cy_)) / den
        w1 = ((cy_ - ay) * (gx - cx_) + (ax - cx_) * (gy - cy_)) / den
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
        nvec = wu[..., None] * nrm[a] + wv[..., None] * nrm[b] + ww[..., None] * nrm[c]
        uvm[y0:y1, x0:x1][better] = np.stack([u, v], axis=-1)[better]
        nrm_m[y0:y1, x0:x1][better] = nvec[better]
    return uvm, nrm_m, zbuf


LIGHT = np.array([0.35, 0.55, 0.75]) / np.linalg.norm([0.35, 0.55, 0.75])


def shade(uvm, nrm_m, zbuf, tex):
    tex_h, tex_w = tex.shape[:2]
    u = np.mod(uvm[..., 0], 1.0)
    v = np.mod(uvm[..., 1], 1.0)
    x = np.clip((u * (tex_w - 1)).astype(int), 0, tex_w - 1)
    y = np.clip((v * (tex_h - 1)).astype(int), 0, tex_h - 1)
    col = tex[y, x].astype(np.float32)
    nv = nrm_m / np.maximum(np.linalg.norm(nrm_m, axis=-1, keepdims=True), 1e-6)
    lam = np.clip((nv * LIGHT).sum(-1), 0, 1)
    out = np.clip(col * (0.45 + 0.62 * lam)[..., None], 0, 255).astype(np.uint8)
    out[zbuf > 1e8] = 0
    return out


def draw_ball(img, pos, centre2d, radius_px, colour):
    """Draw a shaded ball on the picture, like the game draws a 3D eye ball."""
    if radius_px < 1:
        return
    cx, cy = centre2d
    H, W = img.shape[:2]
    x0, x1 = max(int(cx - radius_px), 0), min(int(cx + radius_px) + 1, W)
    y0, y1 = max(int(cy - radius_px), 0), min(int(cy + radius_px) + 1, H)
    if x0 >= x1 or y0 >= y1:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
    dx = (gx - cx) / radius_px
    dy = (gy - cy) / radius_px
    d2 = dx * dx + dy * dy
    inside = d2 <= 1.0
    if not inside.any():
        return
    nz = np.sqrt(np.clip(1 - d2, 0, 1))
    lam = np.clip(dx * LIGHT[0] + (-dy) * LIGHT[1] + nz * LIGHT[2], 0, 1)
    lit = 0.30 + 0.85 * lam
    ball = np.clip(np.array(colour, dtype=np.float32)[None, None, :] * lit[..., None], 0, 255)
    region = img[y0:y1, x0:x1]
    region[inside] = ball[inside].astype(np.uint8)
    img[y0:y1, x0:x1] = region


def draw_fluffy_eyes(picture, pos, nrm, size, radius, height=None):
    W, H = size
    _, _, z, fpix = project(pos, size)
    for (x, y, zz, nx, ny, nz, r) in face_eyes_with_normals(pos, nrm, radius, height):
        depth = DIST - zz
        cx = W / 2 + fpix * x / depth
        cy = H / 2 - fpix * (y + 0.04) / depth
        rpix = fpix * r / depth * 0.95
        draw_ball(picture, pos, (cx, cy), rpix, (0x2A, 0x21, 0x42))
        # The white shine sits up and to the left of the middle of the eye.
        sx = cx + fpix * (nx * r * 0.6 - r * 0.12) / depth
        sy = cy - fpix * (ny * r * 0.6 + r * 0.36) / depth
        draw_ball(picture, pos, (sx, sy), max(rpix * 0.30, 1.0), (255, 255, 255))


def font(size):
    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def sheet(model_name, tiles, labels_top, labels_side, path):
    tw, th = TILE
    head, left = 66, 104
    cols, rows = len(labels_top), len(labels_side)
    img = Image.new("RGB", (left + cols * tw, head + rows * th), (18, 12, 43))
    d = ImageDraw.Draw(img)
    d.text((10, 6), model_name, fill=(253, 224, 71), font=font(20))
    d.text(
        (10, 28), "ROUGH PREVIEW - the light and the camera are not the game",
        fill=(148, 163, 184), font=font(11)
    )
    for c, lab in enumerate(labels_top):
        d.text((left + c * tw + 10, 44), lab, fill=(196, 181, 253), font=font(15))
    for r, lab in enumerate(labels_side):
        d.text((10, head + r * th + th // 2 - 8), lab, fill=(94, 234, 212), font=font(14))
    for (r, c), tile in tiles.items():
        img.paste(tile, (left + c * tw + 4, head + r * th + 4))
    img.save(path)
    return path


PLAIN_BODY = {
    "Galaxy Ram": (92, 52, 190),
    "Pink Fluffy": (240, 120, 180),
    "Crystal Creature": (120, 180, 240),
}


def main():
    Image.MAX_IMAGE_PIXELS = None
    print(
        "Rules read from the game code: eye rule sat <= %.2f, light <= %.2f, light >= %.2f; "
        "bright floor %.2f + %.2f; face eyes height %.2f spread %.2f, radius %.3f"
        % (RULES["eye_max_sat"], RULES["eye_max_dark"], RULES["eye_min_bright"],
           RULES["bright_floor"], RULES["bright_margin"], RULES["face_height"],
           RULES["face_spread"], RULES["eye_radius"])
    )
    print("Palette: %s (hue %.2f, saturation x%.2f, light x%.2f)"
          % (PALETTE["name"], PALETTE["hue"], PALETTE["sat"], PALETTE["light"]))
    models = [
        ("Fluffy Creature", "models/fluffy_creature.glb", "textures/fluffy_face.png", True, False),
        ("Blue Puffle", "models/blue_puffle.glb", "textures/puffle_face.png", False, False),
        ("Purple Hero (Puffle)", "models/puffle.glb", None, False, False),
        # The penguin is the whole-body model: only its eyes keep their colour.
        ("Penguin", "models/penguin.glb", "textures/penguin_base.png", False, True),
        ("New Puffle", "models/puffle_new.glb", "textures/puffle_new_atlas.png", False, False),
        ("Galaxy Ram", "models/galaxy_ram.glb", None, True, False),
        ("Pink Fluffy", "models/pink_fluffy.glb", None, True, False),
        ("Crystal Creature", "models/crystal_creature.glb", None, True, False),
    ]
    made = []
    for name, glb, texpath, wants_eyes, only_eyes in models:
        pos, nrm, uv, idx, img = load_glb(ASSETS + glb)
        raw_pos, raw_nrm = pos.copy(), nrm.copy()
        pos, nrm, centre, dim = normalize(pos, nrm)
        if uv is None:
            uv = cylindrical_uv(raw_pos)
        if img is not None:
            tex = img
        elif texpath is not None:
            tex = Image.open(ASSETS + texpath).convert("RGB")
        else:
            # Untextured models (no UVs in the file): a plain body colour, like the game's tint.
            tex = Image.new("RGB", (512, 512), PLAIN_BODY.get(name, (150, 150, 200)))
        base_rgb = np.array(tex.resize((512, 512), Image.LANCZOS), dtype=np.float32)
        uvm, nrm_m, zbuf = rasterize(pos, nrm, uv, idx, TILE)

        # The blue puffle has its own eye height in GameViewModel.kt; the others use the shared one.
        eye_height = None
        vm = open(ROOT + "ui/GameViewModel.kt").read()
        if name.startswith("Blue"):
            blk = vm[vm.index('"char_puffle5"'):]
            eye_height = float(re.search(r"faceEyeHeight = (-?[\d.]+)f", blk).group(1))
        elif name in ("Galaxy Ram", "Pink Fluffy", "Crystal Creature"):
            # The new characters set their own eye height in GameViewModel.kt.
            blk = vm[vm.index('"' + glb.replace("models/", "models/") + '"'):]
            m = re.search(r"faceEyeHeight = (-?[\d.]+)f", blk)
            eye_height = float(m.group(1)) if m else None

        def picture(rgb):
            shot = shade(uvm, nrm_m, zbuf, rgb)
            if wants_eyes:
                # The real model is not normalised in the app, so the eyes are placed on the
                # normalised copy with the same rule.
                draw_fluffy_eyes(shot, pos, nrm, TILE, RULES["eye_radius"], eye_height)
            return Image.fromarray(shot)

        keep = eye_mask(base_rgb, only_eyes)
        original = picture(base_rgb)
        tiles = {}
        for r, mode in enumerate(MODES):
            # The same original picture starts each row, so every mode is easy to compare.
            tiles[(r, 0)] = original
            for c, (st, _lab) in enumerate(STRENGTHS):
                tiles[(r, c + 1)] = picture(recolor(base_rgb, mode, st, keep, only_eyes))
        path = OUT + "skin_modes_" + name.split()[0].lower() + ".png"
        sheet(name, tiles, ["Original", "Light", "Normal", "Max"], MODES, path)
        made.append(path)
        print("wrote", path)
    return made


if __name__ == "__main__":
    main()
