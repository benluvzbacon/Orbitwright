"""Exports every model and texture of the mod into src/main/resources."""
import os, sys, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from concurrent.futures import ProcessPoolExecutor
sys.path.insert(0, os.path.dirname(__file__))
import multiverse
from suits import SUITS
from machines import MACHINES
from icons import ICONS, icon
from meshlib import render, rot

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/resources/assets/orbitwright')
D = lambda p: os.path.join(ROOT, p)


def img(a, path): os.makedirs(os.path.dirname(D(path)), exist_ok=True); (a if isinstance(a, Image.Image) else Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')).save(D(path), optimize=True)


def job(j):
    kind, n = j
    if kind == 'mesh': return n, ({**SUITS, **MACHINES}[n]()).save(D('meshes'), D('textures/mesh'))
    img(icon(n), f'textures/item/{n}.png'); return n, 0


def rgba(rgb, a): return np.dstack([np.broadcast_to(np.array(rgb, float), (*a.shape, 3)), a])


def grid(s): y, x = np.mgrid[0:s, 0:s] + .5; x = x / s * 2 - 1; y = y / s * 2 - 1; return x, y, np.hypot(x, y)


def particles():
    x, y, r = grid(32)
    for i in range(6):                                          # exhaust: hot core that widens into haze
        t = i / 5; a = np.clip(1 - r / (.55 + .45 * t), 0, 1) ** (1.6 - .7 * t); rng = np.random.default_rng(i); n = np.array(Image.fromarray((rng.random((6, 6)) * 255).astype(np.uint8)).resize((32, 32), 3), float) / 255
        img(rgba((255, 255, 255), 255 * a * (1 - .75 * t) * (1 - t * .6 * n)), f'textures/particle/thruster_{i}.png')
    for i in range(4):
        w = [1, .8, .6, .4][i]; a = np.clip(1 - r / (.35 * w), 0, 1) + .55 * np.clip(1 - r / (.95 * w), 0, 1) ** 2 + .7 * np.clip(1 - np.abs(x) / .07, 0, 1) * np.clip(1 - np.abs(y) / w, 0, 1) + .7 * np.clip(1 - np.abs(y) / .07, 0, 1) * np.clip(1 - np.abs(x) / w, 0, 1)
        img(rgba((255, 255, 255), 255 * np.clip(a, 0, 1)), f'textures/particle/plasma_{i}.png')
    x, y, r = grid(48)
    for i in range(4):                                          # vapour: a few overlapping puffs with soft, uneven edges
        rng = np.random.default_rng(70 + i); a = np.zeros_like(x)
        for k in range(9): q = rng.uniform(0, 6.28); d = rng.uniform(0, .42); s = rng.uniform(.26, .5); a = 1 - (1 - a) * (1 - .62 * np.exp(-(((x - math.cos(q) * d) ** 2 + (y - math.sin(q) * d) ** 2) / (s * s)) * 1.6))
        n = sum(np.array(Image.fromarray((rng.random((c, c)) * 255).astype(np.uint8)).resize((48, 48), 3), float) / 255 * w for c, w in ((5, .5), (10, .3), (20, .2)))
        a = np.clip(a * (.55 + .75 * n), 0, 1) * np.clip((1 - r) / .35, 0, 1); shade = 232 + 23 * np.clip(.5 - y * .7 + (n - .5), 0, 1); img(np.dstack([shade, shade, shade, 255 * a]), f'textures/particle/steam_{i}.png')
    x, y, r = grid(64); a = np.exp(-((r - .82) / .055) ** 2) + .45 * np.exp(-((r - .66) / .12) ** 2) + .12 * np.clip(1 - r, 0, 1)
    img(rgba((255, 255, 255), 255 * np.clip(a, 0, 1)), 'textures/particle/shockwave.png')
    x, y, r = grid(8); img(rgba((255, 255, 255), 255 * np.clip(1.5 - r * 1.7, 0, 1)), 'textures/particle/spark.png')
    x, y, r = grid(16); hexa = np.maximum(np.abs(x), np.abs(x) * .5 + np.abs(y) * .866); k = np.where(hexa < .62, 255., 0) ; c = np.where(hexa[..., None] < .34, [255, 255, 255.], [165, 165, 175.]); img(np.dstack([c, k]), 'textures/particle/nanite.png')
    for i in range(4):                                          # little lightning bolts
        rng = np.random.default_rng(40 + i); im = Image.new('L', (128, 128)); d = ImageDraw.Draw(im); a = rng.uniform(0, 6.28); p = [(64 - math.cos(a) * 52, 64 - math.sin(a) * 52)]
        for k in range(1, 8): j = rng.uniform(-16, 16) if k < 7 else 0; p.append((64 + math.cos(a) * (k * 104 / 7 - 52) - math.sin(a) * j, 64 + math.sin(a) * (k * 104 / 7 - 52) + math.cos(a) * j))
        d.line(p, fill=255, width=5); q = p[3]; d.line([q, (q[0] + rng.uniform(-28, 28), q[1] + rng.uniform(-28, 28))], fill=190, width=3)
        g = np.array(im.filter(ImageFilter.GaussianBlur(5)), float) * 1.1 + np.array(im.filter(ImageFilter.GaussianBlur(1)), float)
        img(rgba((255, 255, 255), np.array(Image.fromarray(np.clip(g, 0, 255).astype(np.uint8)).resize((32, 32), 1), float)), f'textures/particle/arc_{i}.png')


def misc():
    # studio reflection for polished armour: horizon line, soft boxes, sky gradient (additive, so black = nothing)
    x, y, r = grid(128); up = -y
    v = .10 * np.clip(up + .2, 0, 1) + .55 * np.exp(-((up - .30 + .06 * x * x) / .045) ** 2) + .26 * np.exp(-((up - .52) / .16) ** 2) + .16 * np.exp(-((up + .42) / .09) ** 2)
    v += .75 * np.clip(1.25 - np.maximum(np.abs(x - .46) / .13, np.abs(up - .60) / .20) ** 4, 0, 1) + .35 * np.clip(1.2 - np.maximum(np.abs(x + .58) / .09, np.abs(up - .48) / .26) ** 4, 0, 1)
    v *= np.clip((1.02 - r) * 9, 0, 1); c = np.stack([v * 236, v * 244, v * 255], -1); img(np.dstack([c, np.full_like(r, 255)]), 'textures/misc/sheen.png')
    x, y, r = grid(64); g = np.clip(1 - r, 0, 1); a = g ** 2.2 + .9 * np.clip(1 - r / .28, 0, 1); img(np.dstack([np.clip(a, 0, 1)[..., None] * 255 * np.ones(3), np.full_like(r, 255)]), 'textures/misc/glow.png')
    h = np.full((32, 32), .62); h[::4] = 1; h[1::4] = .82; img(np.dstack([h * 255] * 3 + [np.full((32, 32), 255.)]), 'textures/misc/hologram.png')
    # hexagon tiles for the nano shield
    S = 128; yy, xx = np.mgrid[0:S, 0:S].astype(float); best = np.full((S, S), 9e9); sec = best.copy()
    for i in range(-1, 6):
        for j in range(-1, 10):
            cx, cy = (i + (j % 2) * .5) * 32, j * 128 / 8 * 1.0; dx, dy = np.abs(xx - cx) / 32, np.abs(yy - cy) / 32 * 1.1547 * .866 * 1.0; dd = np.maximum(dx, dx * .5 + dy * 1.0); sec = np.where(dd < best, best, np.minimum(sec, dd)); best = np.minimum(best, dd)
    e = np.clip(1 - (sec - best) / .09, 0, 1); v = .16 + .84 * e; img(np.dstack([v * 255] * 3 + [np.full((S, S), 255.)]), 'textures/misc/shield.png')
    # what shines between the nanites that have just locked: a net of small hexagons, some of them alight; the first corner is plain white
    S = 64; yy, xx = np.mgrid[0:S, 0:S].astype(float); r = np.random.default_rng(12); best = np.full((S, S), 9e9); sec = best.copy(); lit = np.zeros((S, S)); W, H = 16, 64 / 6
    for j in range(-1, 8):
        for i in range(-1, 6):
            k = (r := np.random.default_rng((i % 4) * 17 + (j % 6) * 101)).random(); cx, cy = (i + (j % 2) * .5) * W, j * H; dx, dy = np.abs(xx + .5 - cx) / W, np.abs(yy + .5 - cy) / H * .75; dd = np.maximum(dx, dx * .5 + dy)
            sec = np.where(dd < best, best, np.minimum(sec, dd)); lit = np.where(dd < best, .34 if k > .8 else .12 * k, lit); best = np.minimum(best, dd)
    v = np.where(sec - best < .10, 1., lit); v[:2, :2] = 1; img(np.dstack([v * 255] * 3 + [np.full((S, S), 255.)]), 'textures/misc/nanites.png')
    r = np.random.default_rng(5); v = 214 + r.integers(-9, 10, (16, 16)); v[0] = v[:, 0] = 236; v[-1] = v[:, -1] = 176; img(np.dstack([v] * 3 + [np.full((16, 16), 255.)]), 'textures/misc/plating.png')


def wear():
    """what hits leave on armour, 4 x 4 pictures: claws, dents, soot, cracks. Bare metal shines at the edges of every groove."""
    N = 64; sheet = np.zeros((4 * N, 4 * N, 4)); x, y, r = grid(N)
    def over(a, rgb, k): k = np.clip(k, 0, 1)[..., None]; c = np.broadcast_to(np.array(rgb, float), (N, N, 3)); o = k + a[..., 3:] / 255 * (1 - k); a[..., :3] = np.where(o > 0, (c * k + a[..., :3] * a[..., 3:] / 255 * (1 - k)) / np.maximum(o, 1e-6), a[..., :3]); a[..., 3] = o[..., 0] * 255
    def groove(a, px, py, wide, rng):                     # along a line of points: chipped paint, a bright lip on the lit side, a dark bottom
        d = np.full((N, N), 9.); s = np.zeros((N, N))
        for i in range(len(px) - 1):
            ax, ay, bx, by = px[i], py[i], px[i + 1], py[i + 1]; l = max((bx - ax) ** 2 + (by - ay) ** 2, 1e-9); t = np.clip(((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / l, 0, 1); q = np.hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)); near = q < d
            d = np.where(near, q, d); s = np.where(near, ((i + t) / (len(px) - 1)), s)
        w = wide * np.clip(1 - np.abs(s * 2 - 1) ** 3, 0, 1); n = np.array(Image.fromarray((rng.random((20, 20)) * 255).astype(np.uint8)).resize((N, N), 0), float) / 255
        up = np.roll(d, 1, 0) - d
        over(a, (150, 156, 164), .85 * (d < w * (1.5 + 1.4 * n))); over(a, (226, 232, 240), 1. * (d < w * 1.35) * (up < 0) + .7 * (d < w * 1.2)); over(a, (30, 31, 36), 1. * (d < w * .72))
    for k in range(4):
        rng = np.random.default_rng(900 + k)
        a = np.zeros((N, N, 4)); n = (3, 3, 2, 3)[k]; bow = rng.uniform(-.25, .25)           # claws: side by side, none as long as the next
        for i in range(n): c = (i - (n - 1) / 2) * 1.35 / n + rng.uniform(-.05, .05); l, m = -rng.uniform(.55, .95), rng.uniform(.55, .95); t = np.linspace(l, m, 9); groove(a, t, c + bow * (t ** 2 - .4) + .10 * t + rng.normal(0, .010, 9), rng.uniform(.062, .100), rng)
        sheet[:N, k * N:(k + 1) * N] = a
        a = np.zeros((N, N, 4)); an = np.arctan2(y, x); edge = .46 + .07 * np.sin(an * 3 + k) + .05 * np.sin(an * 7 + 2 * k); rr = r / edge                # a dent: dark pit, one bright and one shaded side, hair cracks
        for i in range(4 + k): q = rng.uniform(0, 6.28); l = rng.uniform(.62, .95); groove(a, [math.cos(q) * .35, math.cos(q + .1) * l * .7, math.cos(q - .05) * l], [math.sin(q) * .35, math.sin(q + .1) * l * .7, math.sin(q - .05) * l], .030, rng)
        over(a, (160, 165, 172), .9 * (rr < 1.25) * (rng.random((16, 16)).repeat(4, 0).repeat(4, 1) > .22)); side = (x + y) / np.maximum(r, .01) / 1.414; over(a, (236, 240, 246), (rr < 1.1) * np.clip(side, 0, 1)); over(a, (70, 72, 80), (rr < 1.1) * np.clip(-side, 0, 1)); over(a, (34, 35, 40), 1. * (rr < .78)); over(a, (12, 12, 15), 1. * (rr < .48))
        sheet[N:2 * N, k * N:(k + 1) * N] = a
        a = np.zeros((N, N, 4)); n = noise(N, 930 + k, (4, 8, 16, 32)); tongue = .72 + .30 * n - .16 * np.abs(np.sin(an * (3 + k) + n * 5)); f = np.clip((tongue - r) / .55, 0, 1)        # soot, burnt through to the metal in the middle
        over(a, (16, 14, 14), .92 * f ** .7); over(a, (72, 50, 38), .55 * np.clip(1 - np.abs(f - .35) / .2, 0, 1) * (n > .45)); over(a, (150, 150, 156), .9 * (r < .34 + .2 * n) * (rng.random((16, 16)).repeat(4, 0).repeat(4, 1) > .62)); over(a, (20, 18, 18), .5 * (r < .25))
        sheet[2 * N:3 * N, k * N:(k + 1) * N] = a
        a = np.zeros((N, N, 4))                            # a crack that forks
        def branch(px, py, q, l, w, depth):
            xs, ys = [px], [py]
            for _ in range(5): q += rng.normal(0, .42); px += math.cos(q) * l / 5; py += math.sin(q) * l / 5; xs.append(px); ys.append(py)
            groove(a, xs, ys, w, rng)
            if depth:
                for _ in range(2): i = rng.integers(1, 5); branch(xs[i], ys[i], q + rng.choice([-1, 1]) * rng.uniform(.5, 1.1), l * .55, w * .75, depth - 1)
        q = rng.uniform(0, 6.28); branch(0, 0, q, .85, .058, 1); branch(0, 0, q + math.pi + rng.uniform(-.4, .4), .85, .058, 1)
        sheet[3 * N:, k * N:(k + 1) * N] = a
    img(sheet, 'textures/fx/wear.png')
    r = np.random.default_rng(6); v = 222 + r.integers(-10, 11, (8, 8)); v[0] = v[:, 0] = 250; v[-1] = v[:, -1] = 176; img(np.dstack([v] * 3 + [np.full((8, 8), 255.)]), 'textures/particle/flake.png')


def noise(s, seed, oct=(4, 8, 16)):
    r = np.random.default_rng(seed); a = np.zeros((s, s))
    for k, o in enumerate(oct): a += np.array(Image.fromarray((r.random((o, o)) * 255).astype(np.uint8)).resize((s, s), 2 if o < s else 0), float) / 255 / (k + 1)
    return (a - a.min()) / np.ptp(a)


def blocks():
    for n, light, mid, dark, seed in (('titanium', (226, 236, 246), (166, 182, 200), (92, 104, 122), 3), ('palladium', (255, 246, 224), (212, 190, 148), (132, 106, 74), 8)):
        S = 16; r = np.random.default_rng(seed); a = np.zeros((S, S, 4)); blobs = [(3.4, 3.6), (11.2, 2.8), (7.6, 7.8), (2.8, 12), (12.6, 9.8), (9.2, 13.4)]
        for bx, by in blobs:
            k = r.uniform(1.5, 2.2)
            for y in range(S):
                for x in range(S):
                    dx, dy = x + .5 - bx, y + .5 - by; q = abs(dx) * r.uniform(.85, 1.1) + abs(dy) * r.uniform(.85, 1.1)
                    if q < k: a[y, x] = (*[light, mid, mid, dark][0 if dx + dy < -.8 and q < k * .8 else 1 if dx + dy < 1 else 3], 255)
            for _ in range(2):
                x, y = int(bx + r.integers(-3, 4)), int(by + r.integers(-3, 4))
                if 0 <= x < S and 0 <= y < S and a[y, x, 3] == 0: a[y, x] = (*dark, 255)
        img(a, f'textures/block/{n}_ore_overlay.png')
    S = 16
    def metal(base, seed, brush=.06):
        r = np.random.default_rng(seed); k = 1 + r.normal(0, .02, (S, S)) + np.repeat(r.normal(0, brush, (S, 1)), S, 1); return np.dstack([np.array(base, float)[None, None] * k[..., None], np.full((S, S), 255.)])
    t = metal((176, 188, 202), 4); t[0, :, :3] *= 1.2; t[:, 0, :3] *= 1.14; t[-1, :, :3] *= .66; t[:, -1, :3] *= .72; t[7, 1:-1, :3] *= .74; t[8, 1:-1, :3] *= 1.14; t[1:-1, 7, :3] *= .82
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13), (5, 5), (10, 5), (5, 10), (10, 10)): t[y, x, :3] *= .66; t[y - 1, x, :3] *= 1.12
    img(t, 'textures/block/titanium_block.png')
    d = metal((58, 62, 71), 9, .04); d[0, :, :3] *= 1.35; d[-1, :, :3] *= .6; d[:, 0, :3] *= 1.2; d[:, -1, :3] *= .7; d[5, :, :3] *= .6; d[6, :, :3] *= 1.25; d[11, 2:14, :3] = (110, 214, 244); img(d, 'textures/block/machine.png')
    c = metal((40, 43, 50), 12, .05); c[:, :, :3] *= (1 + .22 * np.sin(np.arange(16) * math.pi / 2))[None, :, None]; c[7:9, :, :3] = (92, 214, 246); c[6, :, :3] *= .55; c[9, :, :3] *= .55; img(c, 'textures/block/power_cable.png')
    k = metal((70, 74, 84), 13, .03); k[0, :, :3] *= 1.3; k[:, 0, :3] *= 1.2; k[-1, :, :3] *= .55; k[:, -1, :3] *= .6; k[5:11, 5:11, :3] = (30, 34, 42); k[6:10, 6:10, :3] = (120, 226, 252); k[7:9, 7:9, :3] = (232, 252, 255); img(k, 'textures/block/power_cable_core.png')

    lunar(); multiverse.textures(img)


def lunar():
    S = 16; tile = lambda seed, k: (lambda r: sum(np.array(Image.fromarray(np.tile((r.random((o, o)) * 255).astype(np.uint8), (3, 3))).resize((48, 48), 3), float)[16:32, 16:32] / 255 / (i + 1) for i, o in enumerate(k)))(np.random.default_rng(seed))
    norm = lambda a: (a - a.min()) / np.ptp(a)
    def stone(base, seed, depth, k=(3, 6, 16), warm=0):
        n = norm(tile(seed, k)); v = 1 - depth / 2 + depth * n; return np.dstack([np.array(base, float)[None, None] * v[..., None] * [1 + warm, 1, 1 - warm], np.full((S, S), 255.)])
    def specks(a, seed, n, k):
        r = np.random.default_rng(seed)
        for _ in range(n): x, y = r.integers(0, S, 2); a[y, x, :3] *= k; a[(y + 1) % S, x, :3] *= 2 - k if r.random() < .5 else 1
        return a
    img(specks(specks(stone((197, 194, 190), 21, .16, (4, 8, 16), .004), 22, 9, .86), 23, 7, 1.08), 'textures/block/moon_dust.png')
    rock = specks(stone((172, 170, 168), 24, .34, (2, 5, 16)), 25, 10, .78); img(rock, 'textures/block/lunar_rock.png')
    b = specks(stone((112, 113, 118), 26, .34, (3, 7, 16)), 27, 16, .70); img(b, 'textures/block/lunar_basalt.png')
    o = rock.copy(); r = np.random.default_rng(28)
    for bx, by in ((4, 4), (11, 3), (7, 9), (13, 12), (3, 13)):
        for _ in range(9):
            x, y = int(np.clip(bx + r.normal(0, 1.3), 0, 15)), int(np.clip(by + r.normal(0, 1), 0, 15)); o[y, x, :3] = [(96, 104, 126), (150, 168, 200), (214, 226, 244)][r.integers(0, 3)]
    img(o, 'textures/block/lunar_titanium_ore.png')
    n = norm(tile(29, (3, 8, 16))); ice = np.dstack([168 + 60 * n, 196 + 44 * n, 214 + 34 * n, np.full((S, S), 255.)])
    for i in range(S): ice[i, (i * 2 + 3) % S, :3] = (238, 248, 255); ice[(i * 3 + 5) % S, i, :3] *= .93
    img(ice, 'textures/block/lunar_ice.png')
    a = np.zeros((S, S, 4))                                    # crystal: tall shards that glow at the tips
    for cx, top, half in ((8, 1, 2), (4, 6, 1.6), (12, 5, 1.6), (6, 9, 1.2), (10, 10, 1.2)):
        for y in range(top, S):
            wide = min(half, .6 + (y - top) * .55)
            for x in range(S):
                d = x + .5 - cx
                if abs(d) <= wide: t = (y - top) / (S - top); a[y, x] = (*(np.array([225, 252, 255]) * (1 - t) + np.array([38, 128, 190]) * t) * (1.1 if d < 0 else .82), 255)
    img(a, 'textures/block/helium_crystal.png')
    p = stone((214, 218, 224), 30, .05); p[0, :, :3] *= 1.10; p[:, 0, :3] *= 1.07; p[-1, :, :3] *= .70; p[:, -1, :3] *= .74; p[8, 1:-1, :3] *= .86
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)): p[y, x, :3] *= .62
    img(p, 'textures/block/habitat_panel.png')
    l = p.copy(); l[3:13, 3:13, :3] = (255, 250, 236); l[3, 3:13, :3] = l[12, 3:13, :3] = (222, 226, 226); l[3:13, 3, :3] = l[3:13, 12, :3] = (222, 226, 226); l[7:9, 4:12, :3] = (255, 255, 255); img(l, 'textures/block/habitat_lamp.png')
    n = norm(tile(31, (4, 9, 16))); crease = np.abs(norm(tile(32, (5, 11))) - .5) * 2; v = .62 + .5 * n + .35 * (crease < .12) - .22 * (crease > .86); img(np.dstack([232 * v, 172 * v, 62 * v, np.full((S, S), 255.)]), 'textures/block/gold_foil.png')
    q = stone((62, 66, 76), 33, .08); q[0, :, :3] *= 1.35; q[-1, :, :3] *= .6; q[:, 0, :3] *= 1.2; q[:, -1, :3] *= .7; q[2:5, 2:14, :3] = (28, 32, 40); q[3, 3:13:2, :3] = (110, 226, 150); q[7:14, 3:13, :3] = (30, 36, 44)
    for x in range(4, 13, 2): q[8:13, x, :3] = (96, 204, 232)
    img(q, 'textures/block/life_support_unit.png')
    yy, xx = np.mgrid[0:S, 0:S] + .5 - 8; rr = np.hypot(xx, yy); t = stone((62, 66, 76), 34, .08); t[0, :, :3] *= 1.3; t[-1, :, :3] *= .6; t[:, 0, :3] *= 1.2; t[:, -1, :3] *= .7
    t[..., :3] = np.where((rr < 6)[..., None], (26, 30, 38), t[..., :3]); fan = (rr < 5.4) & (np.sin(np.arctan2(yy, xx) * 5 + rr * .5) > .1); t[..., :3] = np.where(fan[..., None], (120, 214, 236), t[..., :3]); t[..., :3] = np.where((rr < 1.3)[..., None], (220, 246, 255), t[..., :3]); img(t, 'textures/block/life_support_top.png')
    x, y, r = grid(16); g = np.clip(1 - r, 0, 1); rng = np.random.default_rng(35)
    for i in range(3): img(rgba((255, 255, 255), 255 * np.clip(g * 1.6 - rng.random((16, 16)) * .55, 0, 1)), f'textures/particle/moon_dust_{i}.png')


def field(n):
    """smooth noise between 0 and 1, for the land on the icon"""
    rng = np.random.default_rng(41); a = np.zeros((n, n))
    for f, w in ((5, 1.), (11, .55), (23, .3), (61, .2)): a += w * np.array(Image.fromarray(rng.random((f, f)).astype(np.float32)).resize((n, n), 3), float)
    return (a - a.min()) / (a.max() - a.min())


def logo():
    """the Peregrine climbing over the edge of the world, wings swept back"""
    N = 1024; m = MACHINES['starship'](); pose = {'wing_left': rot('y', 20), 'wing_right': rot('y', -20)}
    a, b = [np.array(render(m, size=(N, N), yaw=-38, pitch=24, center=(3, 32, 4), scale=4.55, pose=pose, hide=('gear_front', 'gear_left', 'gear_right'), bg=(k,) * 3), float) for k in (0, 90)]
    al = np.clip(1 - (b - a).mean(-1) / 90, 0, 1)[..., None]; y, x = np.mgrid[0:N, 0:N] / (N / 2) - 1; r = np.hypot(x + .25, y - 2.05); rng = np.random.default_rng(3)
    up = np.clip((r - 1.55) / .9, 0, 1); sky = np.stack([8 + 52 * (1 - up) ** 3, 12 + 92 * (1 - up) ** 2.4, 30 + 160 * (1 - up) ** 2], -1)
    land = field(N); sea = land < .55; k = np.clip(1.25 - (1.55 - r) * 1.1, .25, 1.2)[..., None]
    ground = np.where(sea[..., None], np.stack([18 + 30 * land, 62 + 60 * land, 122 + 80 * land], -1), np.stack([70 + 70 * land, 104 + 50 * land, 58 + 30 * land], -1)) * k + 70 * np.clip(1 - (1.55 - r) / .22, 0, 1)[..., None] ** 2 * [.5, .8, 1]
    sky = np.where((r < 1.55)[..., None], ground, sky) + 190 * np.exp(-((r - 1.55) / .02) ** 2)[..., None] * [.55, .85, 1]
    st = (rng.random((N // 4, N // 4)) > .9955).repeat(4, 0).repeat(4, 1) & (r > 1.8); sky = sky + (st * rng.uniform(70, 230, (N // 4, N // 4)).repeat(4, 0).repeat(4, 1))[..., None]
    sun = np.hypot(x + .62, y + .62); sky = sky + (255 * np.exp(-(sun / .10) ** 2) + 120 * np.exp(-sun / .22))[..., None] * [1, .86, .62]
    out = np.clip(a + sky * (1 - al), 0, 255); e = np.maximum(np.abs(x), np.abs(y)); out = np.where((e > .955)[..., None], [240, 116, 30], out)
    for n, f in ((256, 'icon.png'),): img(np.dstack([np.array(Image.fromarray(out.astype(np.uint8)).resize((n, n), 1), float), np.full((n, n), 255.)]), f)
    Image.fromarray(out.astype(np.uint8)).resize((512, 512), 1).save(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'logo.png'))


def gui():
    S = 256; x, y, r = grid(S); a = np.zeros((S, S))
    for r0, w, k in ((.96, .012, 1), (.80, .005, .55)): a += np.clip((w - np.abs(r - r0)) * S / 2 + .5, 0, 1) * k
    an = np.degrees(np.arctan2(y, x)) % 360; a += np.clip((.03 - np.abs(r - .88)) * S / 2, 0, 1) * ((an % 6) < 2.2) * .8; img(rgba((255, 255, 255), 255 * np.clip(a, 0, 1)), 'textures/gui/dial.png')
    x, y, r = grid(128); v = np.clip(r - .55, 0, 1) ** 1.5; img(rgba((255, 255, 255), 255 * np.clip(v * 1.5, 0, 1)), 'textures/gui/vignette.png')


if __name__ == '__main__':
    for p in ('meshes', 'textures/mesh', 'textures/item'): os.makedirs(D(p), exist_ok=True)
    only = sys.argv[1:]
    jobs = ([('mesh', n) for n in (*SUITS, *MACHINES)] if not only or 'mesh' in only else []) + ([('icon', n) for n in ICONS] if not only or 'icon' in only else [])
    with ProcessPoolExecutor(10) as ex:
        r = list(ex.map(job, jobs))
    if not only or 'tex' in only: particles(); misc(); wear(); blocks(); gui(); logo()
    print('quads', sum(q for _, q in r), {n: q for n, q in r if q})
