"""Render the penguin plain and with My UV Skin from a photo, side by side.

The picture is the real pattern path of the game (TexturePainter.patternOnModelBitmap): the photo
is repeated with the mirror tile in the model UV space, the body light comes from the model, and
the pixels of the eye mask keep their own colour. The penguin is the whole-body model, so the mask
holds only the dark eyes and their grey shine.
"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, "tools")
import skin_mode_render as R  # noqa: E402

ASSETS = "app/src/main/assets/"
MODEL = ASSETS + "models/penguin.glb"
TEXTURE = ASSETS + "textures/penguin_base.png"
PHOTO = ASSETS + "textures/sprinkles.jpg"
OUT = "out/penguin_uv_skin.png"
SIZE = 512
REPEAT = 3
TILE = (300, 320)


def eye_only_mask(rgb):
    """TexturePainter.isEyeOnlyPixel: grey or very dark. No bright mark."""
    _, s, l = R.rgb_to_hsl(rgb)
    return (s <= 0.11) | (l <= 0.14)


def light_of(rgb):
    return R.rgb_to_hsl(rgb)[2]


def mirror_tile(v, size):
    m = v % (size * 2)
    return np.where(m < size, m, size * 2 - 1 - m)


def pattern_on_model(base_rgb, pattern_rgb, repeat, mask):
    """TexturePainter.patternOnModelBitmap, in numpy."""
    size = base_rgb.shape[0]
    light = light_of(base_rgb)
    mean_light = max(0.08, float(light[~mask].mean()) if (~mask).any() else 0.5)

    ys, xs = np.meshgrid(np.arange(size), np.arange(size), indexing="ij")
    py = mirror_tile(ys * max(1, repeat), size)
    px = mirror_tile(xs * max(1, repeat), size)
    pat = pattern_rgb[py, px]

    ph, ps, pl = R.rgb_to_hsl(pat)
    model_l = light
    new_l = np.clip(pl * (model_l / mean_light), 0.05, 0.95)
    out = R.hsl_to_rgb(ph, ps, new_l)
    out = np.where(mask[..., None], base_rgb, out)
    return np.clip(np.round(out), 0, 255)


def look(pos, nrm, uv, idx, tex):
    uvm, nm, zb = R.rasterize(pos, nrm, uv, idx, TILE)
    return Image.fromarray(R.shade(uvm, nm, zb, tex))


def face_crop(img, box=(60, 40, 240, 200), scale=2):
    return img.crop(box).resize(
        ((box[2] - box[0]) * scale, (box[3] - box[1]) * scale), Image.LANCZOS
    )


def font(size):
    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def main():
    pos, nrm, uv, idx, img = R.load_glb(MODEL)
    raw_pos = pos.copy()
    pos, nrm, centre, dim = R.normalize(pos, nrm)
    if uv is None:
        uv = R.cylindrical_uv(raw_pos)

    base = np.asarray(
        Image.open(TEXTURE).convert("RGB").resize((SIZE, SIZE), Image.LANCZOS), dtype=np.float32
    )
    photo = np.asarray(
        Image.open(PHOTO).convert("RGB").resize((SIZE, SIZE), Image.LANCZOS), dtype=np.float32
    )
    mask = eye_only_mask(base)
    painted = pattern_on_model(base, photo, REPEAT, mask)
    print("eye pixels kept: %d (%.2f%% of the texture)" % (mask.sum(), 100 * mask.mean()))

    plain_front = look(pos, nrm, uv, idx, base)
    # Side view: turn the model 65 degrees around the up axis, the same way the skin sheet does.
    a = np.radians(65)
    ca, sa = np.cos(a), np.sin(a)
    p2, n2 = pos.copy(), nrm.copy()
    x, z = p2[:, 0].copy(), p2[:, 2].copy()
    p2[:, 0], p2[:, 2] = x * ca - z * sa, x * sa + z * ca
    x, z = n2[:, 0].copy(), n2[:, 2].copy()
    n2[:, 0], n2[:, 2] = x * ca - z * sa, x * sa + z * ca
    plain_side = look(p2, n2, uv, idx, base)
    skin_front = look(pos, nrm, uv, idx, painted)
    skin_side = look(p2, n2, uv, idx, painted)

    tw, th = TILE
    head, left = 104, 116
    sheet = Image.new("RGB", (left + 2 * tw + 8, head + 3 * th + 16), (18, 12, 43))
    d = ImageDraw.Draw(sheet)
    d.text((10, 8), "Penguin: plain, and with My UV Skin from a photo", fill=(253, 224, 71),
           font=font(20))
    d.text((10, 32), "ROUGH PREVIEW - the light and the camera are not the game",
           fill=(148, 163, 184), font=font(11))
    d.text((10, 50), "Photo: textures/sprinkles.jpg, pattern repeat 3, mirror tile",
           fill=(148, 163, 184), font=font(11))
    d.text((left + 10, 76), "Plain", fill=(196, 181, 253), font=font(16))
    d.text((left + tw + 18, 76), "My UV Skin", fill=(196, 181, 253), font=font(16))
    for r, lab in enumerate(["Front", "Side 65°", "Face close up"]):
        d.text((10, head + r * th + th // 2 - 8), lab, fill=(94, 234, 212), font=font(14))

    sheet.paste(plain_front, (left + 4, head + 4))
    sheet.paste(skin_front, (left + tw + 12, head + 4))
    sheet.paste(plain_side, (left + 4, head + th + 4))
    sheet.paste(skin_side, (left + tw + 12, head + th + 4))
    sheet.paste(face_crop(plain_front), (left + 4, head + 2 * th + 4))
    sheet.paste(face_crop(skin_front), (left + tw + 12, head + 2 * th + 4))
    sheet.save(OUT)
    Image.fromarray(painted.astype(np.uint8)).save("out/penguin_uv_skin_texture.png")
    print("wrote", OUT, "and out/penguin_uv_skin_texture.png")


if __name__ == "__main__":
    main()
