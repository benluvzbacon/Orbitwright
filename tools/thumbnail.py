"""Puts the YouTube thumbnail together from pictures of the game: thumbnail.py <folder with pictures> <suit> <out.png> [ship pose] [suit pose]
The pictures come from the scene film_thumb: the same view with and without suit and ship, so that both can be cut out cleanly."""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
from scipy import ndimage as nd

src, suit, out = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
ship_at, suit_at = int(sys.argv[4]) if len(sys.argv) > 4 else 1, int(sys.argv[5]) if len(sys.argv) > 5 else 8
W, H = 3840, 2160


def load(name): return np.asarray(Image.open(src / f'{name}.png').convert('RGB')).astype(np.float32) / 255


def cut(k, left):
    """One of the two things in the picture with its transparency; the split between them is a free column."""
    a, b = load(f'{suit}_{k}'), load(f'{suit}_without_{k}'); side = np.arange(W) < (1872 if k in (1, 2, 3, 5, 6) else 1940); side = side if left else ~side
    d = np.abs(a - b).max(2) * side
    solid = nd.binary_opening(d > .13, iterations=3)
    lab, n = nd.label(solid); size = nd.sum(solid, lab, range(1, n + 1)); core = np.isin(lab, [i + 1 for i in range(n) if size[i] > (30_000 if left else 3000)])
    core = np.pad(core, 60)
    faint = np.pad(nd.gaussian_filter(d, 3) > .035, 60)                     # dark parts of the suit differ only a little from the sky
    core = nd.binary_closing(core, iterations=6) | nd.binary_closing(core, iterations=30) & faint if left else nd.binary_closing(core, iterations=6)
    if left:                                                                # the hand is cut by the edge of the picture: what lies between belongs to it
        ys = np.nonzero(core[:, 62])[0]
        if len(ys): core[ys.min():ys.max() + 1, 60] = True
    core = nd.binary_opening(nd.binary_fill_holes(core), iterations=2)[60:-60, 60:-60]
    lab, n = nd.label(core); size = nd.sum(core, lab, range(1, n + 1)); body = lab == 1 + int(np.argmax(size))
    m = nd.gaussian_filter(nd.binary_erosion(body, iterations=1, border_value=1).astype(np.float32), 1.4)
    # near the outline, darkness is no part of the thing but the edge of a light: the sky shows through it
    deep = np.clip(nd.distance_transform_edt(np.pad(body, 1, mode='edge'))[1:-1, 1:-1] / (22 if left else 44) - .1, 0, 1); bright = np.clip((nd.gaussian_filter(a.max(2), 1.2) - .06) / .22, 0, 1)
    m = m * np.maximum(deep, bright)
    fade = np.clip(1 - nd.distance_transform_edt(~body) / 45, 0, 1) * np.where(np.arange(H)[:, None] < H * .74, 1, 0)
    return a, m, np.clip(a - b, 0, 1) * (fade * (1 - m))[..., None]          # picture, outline, light around it


def place(im, m, scale, dx, dy, box=None):
    """Scaled about the middle of the thing, then moved."""
    ys, xs = np.nonzero((m if box is None else box) > .5); y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1; g = 70
    y0, y1, x0, x1 = max(0, y0 - g), min(H, y1 + g), max(0, x0 - g), min(W, x1 + g)
    rgba = Image.fromarray((np.dstack([im, m])[y0:y1, x0:x1] * 255).astype(np.uint8), 'RGBA'); rgba = rgba.resize((round(rgba.width * scale), round(rgba.height * scale)), Image.LANCZOS)
    lay = Image.new('RGBA', (W, H)); lay.paste(rgba, (round((x0 + x1) / 2 - rgba.width / 2 + dx), round((y0 + y1) / 2 - rgba.height / 2 + dy)))
    return lay


def over(base, lay, shade=None):
    a = np.asarray(lay).astype(np.float32) / 255; al = a[..., 3:]; return base * (1 - al) + a[..., :3] * al


def light(base, x, y, r, color, k):
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); f = np.exp(-((xx - x) ** 2 + (yy - y) ** 2) / (2 * r * r))[..., None] * k
    return 1 - (1 - base) * (1 - f * np.array(color, np.float32))


def blur(m, r):
    s = Image.fromarray((np.clip(m, 0, 1) * 255).astype(np.uint8)); return np.asarray(s.resize((W // 4, H // 4)).filter(ImageFilter.GaussianBlur(r / 4)).resize((W, H), Image.BILINEAR)).astype(np.float32)[..., None] / 255


def blur_rgb(p, r): return np.dstack([blur(p[..., i], r) for i in range(3)])


# the sky, brighter than in the game
sky = load(f'{suit}_without_{suit_at}'); pic = np.clip(sky * 1.18, 0, 1)
pic = light(pic, 1000, 900, 900, (.10, .42, .95), .55); pic = light(pic, 3300, 300, 900, (.55, .22, .75), .30)
pic = np.maximum(pic, np.clip(sky * 1.25, 0, 1))
# the Moon
moon = load(f'{suit}_without_10'); lum = moon.max(2); cy, cx, r = 0, 0, 0
lab, n = nd.label(nd.binary_opening(lum > .05, iterations=8)); size = nd.sum(lum > 0, lab, range(1, n + 1)); big = lab == 1 + int(np.argmax(size)); ys, xs = np.nonzero(big)
cy, cx, r = (ys.min() + ys.max()) / 2, (xs.min() + xs.max()) / 2, (xs.max() - xs.min()) / 2
yy, xx = np.mgrid[0:H, 0:W]; disc = np.clip(r - np.hypot(xx - cx, yy - cy), 0, 1).astype(np.float32)
MOON = dict(scale=1.15, x=3420, y=400)
glow = np.exp(-np.clip(np.hypot(xx - MOON['x'], yy - MOON['y']) - r * MOON['scale'], 0, None) / 130)[..., None] * .5
pic = 1 - (1 - pic) * (1 - glow * np.array((.75, .85, 1)))
pic = over(pic, place(np.clip(moon * 1.45 + .03, 0, 1) ** .85, disc, MOON['scale'], MOON['x'] - cx, MOON['y'] - cy))

# the words
def words(text, size, x, y, top, low, lean=.12):
    f = ImageFont.truetype('C:/Windows/Fonts/seguibl.ttf', size); m = Image.new('L', (W, H)); ImageDraw.Draw(m).text((x, y), text, font=f, fill=255, anchor='ls')
    m = m.transform((W, H), Image.AFFINE, (1, lean, -lean * y, 0, 1, 0), Image.BICUBIC); a = np.asarray(m).astype(np.float32) / 255
    edge = np.asarray(m.filter(ImageFilter.MaxFilter(3)).resize((W // 2, H // 2)).filter(ImageFilter.MaxFilter(21)).resize((W, H), Image.BICUBIC)).astype(np.float32)[..., None] / 255
    t = np.clip((yy - (y - size * .72)) / (size * .72), 0, 1)[..., None]
    return a[..., None], edge, np.array(top) * (1 - t) + np.array(low) * t


def front(k, left, scale, dx, dy, gain, shadow, rim):
    """Suit or ship: shadow on what lies behind, then the thing itself, then its lights."""
    global pic
    im, m, shine = cut(k, left); lay = place(np.clip(im * gain, 0, 1), m, scale, dx, dy); s = np.asarray(lay)[..., 3] / 255
    pic = pic * (1 - blur(s, 60) * shadow); pic = 1 - (1 - pic) * (1 - blur(s, 22) * np.array((.35, .75, 1)) * rim); pic = over(pic, lay)
    glow = np.asarray(place(shine, np.ones((H, W)), scale, dx, dy, m)).astype(np.float32)[..., :3] / 255; pic = 1 - (1 - pic) * (1 - glow)


def fit(text, width):
    size = 100
    while ImageFont.truetype('C:/Windows/Fonts/seguibl.ttf', size).getlength(text) < width: size += 4
    return size


LEFT, WIDE = 1790, 1880
one, two = fit('SCRAP TO', WIDE * .97), fit('SPACE', WIDE)
for text, size, x, y, top, low in (('SCRAP TO', one, LEFT, 520, (1, 1, 1), (.80, .90, 1)), ('SPACE', two, LEFT - 50, 560 + round(two * .73), (1, .93, .35), (1, .55, .05))):
    a, edge, c = words(text, size, x, y, top, low)
    pic = pic * (1 - blur(edge[..., 0], 60) * .75); pic = pic * (1 - edge) + np.array((.02, .03, .08)) * edge; pic = pic * (1 - a) + c * a
front(ship_at, False, .90, 60, 520, 1.12, .55, .25)
front(suit_at, True, 1.02, -30, 40, 1.06, .45, .55)

# a little more punch
g = pic.mean(2, keepdims=True); pic = np.clip(g + (pic - g) * 1.12, 0, 1); pic = np.clip((pic - .5) * 1.05 + .5, 0, 1)
pic = 1 - (1 - pic) * (1 - blur_rgb(np.clip(pic - .82, 0, 1) * 2.2, 40) * .35)
Image.fromarray((np.clip(pic, 0, 1) * 255).astype(np.uint8)).resize((1920, 1080), Image.LANCZOS).save(out, **({'quality': 94, 'subsampling': 0, 'optimize': True} if out.endswith('.jpg') else {}))
