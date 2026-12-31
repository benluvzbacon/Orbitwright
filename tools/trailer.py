"""Cuts the trailer: takes the clips the game has filmed (see src/harness, FilmActOne to FilmActThree), the sounds noted beside them and the music
of trailer_music.py, sets the titles and writes one film.
usage: trailer.py <folder with clips> <music.wav> <out.mp4> [draft]        needs OW_FFMPEG
       trailer.py <folder with clips> - <out.png> stills                     one picture out of the middle of every shot"""
import json, os, subprocess, sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
import numpy as np
import soundfile as sf
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy.signal import butter, sosfilt

FF = os.environ['OW_FFMPEG']; FPS = 60; BEAT = 30; SR = 48000                    # 120 beats a minute: a beat is 30 pictures
ROOT = Path(__file__).resolve().parent.parent
W, H = 1920, 1080
ICE, GOLD, WHITE = (120, 226, 255), (255, 196, 92), (255, 255, 255)

# clip, length in beats, second of the clip it starts at, options
#   speed: pictures taken per picture shown · fade: beats of fading in from black · out: beats of fading to black · mix: beats of the shot before still seen · flash: white at the cut
#   frame: smaller, above a strip for the lettering · crop: size of the part shown and its left and top edge
#   vol: loudness of the clip's own sounds
SHOTS = [
    ('dawn', 9, 0, dict(fade=3)), ('valley', 7, 0, {}),
    ('book', 8, 0, dict(vol=1.2, frame=.84)), ('forge_wide', 4, 0, {}), ('forge_close', 4, 0, {}), ('forge_last', 3, 0, {}), ('mk1', 5, .3, {}),
    ('hall', 4, 0, {}), ('build_chest', 3, .2, {}), ('build_helmet', 3, .2, {}), ('dress_own', 2, 1.9, {}), ('dress_low', 2, 3.5, {}), ('dress_own', 1, 5.8, {}), ('dress_low', 4, 7.6, dict(out=.12)), (None, 1, 0, {}),
    ('takeoff', 3, .35, dict(flash=1)), ('river', 6, 0, {}), ('visor', 4, .3, {}), ('clouds', 3, .5, {}),
    ('pulsars', 5, .2, {}), ('corebeam', 5, .9, {}), ('missiles', 4, .3, {}),
    *[('suit_mk_%d' % n, 1, .5, dict(vol=.5)) for n in (1, 2, 3, 4, 5, 42, 43, 44, 50, 85)],
    ('bays', 2, .3, dict(speed=2)), ('parts_own', 5, 2.4, {}), ('catch', 5, .6, {}),
    ('drop', 7, 4.6, dict(crop=(.86, .14, .03))), ('board', 2, 2.5, {}), ('board', 3, 5.1, {}), ('mammoth', 4, 1.0, {}), ('nano_mk_85', 4, .3, {}), ('tool_mk_85', 2, .3, {}), ('tool_mk_50', 2, .3, {}),
    ('rise', 14, 0, dict(mix=1, speed=2)), ('orbit', 6, 0, dict(mix=1)),
    ('pad', 4, .4, dict(flash=.6)), ('liftoff', 4, 1.2, {}), ('flyby', 3, .8, {}), ('chase', 4, .5, {}), ('guns', 5, .3, {}), ('space', 4, 1.4, {}),
    ('moonwalk', 8, .3, {}), ('lunar_flight', 7, .3, {}), ('site', 5, .6, {}),
    ('sunrise', 20, 1.0, dict(flash=.8, out=3)),
]

# beat it comes, beats it stays, big line, small line, style
TITLES = [
    (4, 8, 'START WITH NOTHING', None, 'left'),
    (16.5, 7, 'A QUEST BOOK LEADS THE WAY', '80 quests, from scrap to the Moon', 'strip'),
    (25, 9.5, 'FORGE YOUR FIRST SUIT', 'Hammer, anvil and a pile of scrap', 'left'),
    (40.5, 9, 'BUILD A WORKSHOP', 'Machines that build every suit piece by piece', 'left'),
    (50.5, 7, 'SUIT UP', None, 'left'),
    (63.5, 5.5, 'FLY ANYWHERE', 'Land that reaches all the way to the horizon', 'left'),
    (76.5, 11, 'FIGHT BACK', 'Pulsars, corebeam, homing missiles', 'left'),
    *[(90 + i, 1, 'MK %d' % n, None, 'number') for i, n in enumerate((1, 2, 3, 4, 5, 42, 43, 44, 50, 85))],
    (102.5, 8.5, 'CALL JIM', 'Write “Jim call mk 42” and the suit comes flying, even in mid-air', 'left'),
    (112.5, 11, 'BRING THE MAMMOTH', 'Dropped from orbit', 'left'),
    (128.3, 7, 'NANOTECH', 'Armor that grows and takes any shape', 'left'),
    (141, 9, 'KEEP CLIMBING', None, 'left'),
    (156.5, 10, 'FLY THE PEREGRINE', 'Your own starfighter', 'left'),
    (180, 10, 'LAND ON THE MOON', 'Craters, caves and what others left behind', 'left'),
    (200.5, 19.5, 'ORBITWRIGHT', None, 'name'),
]
BEATS = sum(s[1] for s in SHOTS); FRAMES = int(BEATS * BEAT)


# ------------------------------------------------------------------ lettering

def font(size, style):
    f = ImageFont.truetype('C:/Windows/Fonts/bahnschrift.ttf', size); f.set_variation_by_name(style); return f


def spaced(text, f, gap):
    """the letters of a line with the place each has"""
    x, out = 0., []
    for i, c in enumerate(text):
        out.append((c, x)); x += f.getlength(text[i:i + 2]) - f.getlength(text[i + 1:i + 2]) + gap
    return out, x - gap


def line(text, size, style, gap, colour):
    """one line of lettering as a picture with see-through ground"""
    f = font(size, style); letters, w = spaced(text, f, gap); up, down = f.getmetrics(); im = Image.new('L', (int(w) + 8, up + down)); d = ImageDraw.Draw(im)
    for c, x in letters: d.text((x + 2, 0), c, font=f, fill=255)
    return np.asarray(im, np.float32) / 255, np.array(colour, np.float32)


class Board:
    """lettering of one picture: colour and cover, both with light already multiplied in"""
    def __init__(self, s):
        self.w, self.h = int(W * s), int(H * s); self.rgb = np.zeros((self.h, self.w, 3), np.float32); self.a = np.zeros((self.h, self.w), np.float32); self.s = s

    def put(self, mask, colour, x, y, k=1.):
        x, y = int(round(x)), int(round(y)); h, w = mask.shape; x0, y0, x1, y1 = max(x, 0), max(y, 0), min(x + w, self.w), min(y + h, self.h)
        if x1 <= x0 or y1 <= y0: return
        m = mask[y0 - y:y1 - y, x0 - x:x1 - x] * k; q = (slice(y0, y1), slice(x0, x1)); self.rgb[q] = self.rgb[q] * (1 - m[..., None]) + colour * m[..., None]; self.a[q] = self.a[q] * (1 - m) + m


def smooth(x): x = min(1., max(0., x)); return 1 - (1 - x) ** 3
def ease(x): x = min(1., max(0., x)); return x * x * (3 - 2 * x)


_cache = {}


def made(key, make):
    if key not in _cache: _cache[key] = make()
    return _cache[key]


def soft(s, x, y, rx, ry, k):
    """a soft dark patch, so that light ground never swallows the letters"""
    def make():
        yy, xx = np.mgrid[0:int(H * s), 0:int(W * s)].astype(np.float32); return k * np.exp(-(((xx / s - x) / rx) ** 2 + ((yy / s - y) / ry) ** 2))
    return made(('soft', s, x, y, rx, ry, k), make)


def titles(frame, s):
    """darkening and lettering for one picture, or nothing"""
    board = dark = None
    for at, stay, big, small, kind in TITLES:
        t = frame / BEAT - at
        if t < 0 or t >= stay: continue
        board = board or Board(s); gone = ease((stay - t) / .55) if kind != 'number' else 1.; sec = t * .5
        if kind == 'left':
            m, c = made((big, s), lambda: line(big, int(92 * s), 'Bold SemiCondensed', 3 * s, WHITE)); x = 118 * s; y = (820 if small else 862) * s; k = smooth(sec / .5); dy = (1 - k) * 60 * s
            show = m.copy(); cut = int(len(m) * 1.0 - dy); show[max(0, cut):] = 0; board.put(show, c, x + (1 - gone) * -30 * s, y + dy, gone)
            bar = np.ones((max(1, int(5 * s)), max(1, int(m.shape[1] * smooth(sec / .7))))); board.put(bar.astype(np.float32), np.array(ICE, np.float32), x, y - 12 * s, gone)
            if small:
                m2, c2 = made((small, s), lambda: line(small, int(40 * s), 'SemiLight', 1.2 * s, WHITE)); k2 = smooth((sec - .22) / .5); board.put(m2, c2, x + (1 - k2) * 40 * s, y + m.shape[0] + 2 * s, k2 * gone * .95)
            dark = soft(s, 420, 930, 900, 230, .52) * min(1, sec / .3) * gone
        elif kind == 'strip':
            m, c = made((big, s, 'strip'), lambda: line(big, int(64 * s), 'Bold SemiCondensed', 2 * s, WHITE)); m2, c2 = made((small, s, 'strip'), lambda: line(small, int(36 * s), 'SemiLight', 1.2 * s, WHITE)); k, k2 = smooth(sec / .5), smooth((sec - .22) / .5); x = W * (1 - .84) / 2 * s; y = 968 * s
            board.put(m, c, x - (1 - k) * 40 * s, y, k * gone); board.put(m2, c2, W * s - x - m2.shape[1] + (1 - k2) * 40 * s, y + 21 * s, k2 * gone * .95)
        elif kind == 'number':
            m, c = made((big, s), lambda: line(big, int(250 * s), 'Bold SemiCondensed', 2 * s, WHITE)); k = smooth(sec / .16); board.put(m, c, (110 - (1 - k) * 90) * s, 720 * s, .55 + .45 * k)
            board.put(np.ones((int(8 * s) or 1, max(1, int(m.shape[1] * k))), np.float32), np.array(GOLD, np.float32), 118 * s, 716 * s); dark = soft(s, 300, 900, 760, 330, .55)
        else:
            k = smooth(sec / 1.6); f = made(('namefont', s), lambda: font(int(190 * s), 'Bold')); gap = (8 + 26 * k) * s; letters, w = spaced(big, f, gap); x0 = (W * s - w) / 2; mask = Image.new('L', (int(W * s), int(420 * s))); d = ImageDraw.Draw(mask)
            for i, (ch, x) in enumerate(letters): d.text((x0 + x, 80 * s), ch, font=f, fill=int(255 * smooth((sec - .035 * i) / .5)))
            glow = np.asarray(mask.filter(ImageFilter.GaussianBlur(22 * s)), np.float32) / 255; board.put(glow * .5, np.array(ICE, np.float32), 0, 250 * s); board.put(np.asarray(mask, np.float32) / 255, np.array(WHITE, np.float32), 0, 250 * s)
            bw = int(620 * s * smooth((sec - .5) / .8))
            if bw > 0: board.put(np.ones((max(1, int(5 * s)), bw), np.float32), np.array(ICE, np.float32), W * s / 2 - bw / 2, 568 * s)
            for text, size, style, y, since, light in (('Free for Minecraft: Java Edition 1.21.1 with Fabric', 52, 'SemiBold', 604, .9, 1.), ('Download in the description', 44, 'SemiLight', 684, 1.5, .95), ('Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.', 24, 'SemiLight', 1012, 2.0, .8)):
                m2, c2 = made((text, s), lambda: line(text, int(size * s), style, 1.2 * s, WHITE)); k2 = smooth((sec - since) / .6); board.put(m2, c2, W * s / 2 - m2.shape[1] / 2, (y + 14 * (1 - k2)) * s, k2 * light)
            dark = soft(s, 960, 560, 1250, 420, .50) * min(1, sec / .5)
    return board, dark


# ------------------------------------------------------------------ pictures

class Clip:
    def __init__(self, path, start, w, h, speed=1, crop=None):
        self.w, self.h, self.last, self.speed = w, h, None, speed; self.p = None
        if path.exists(): self.p = subprocess.Popen([FF, '-hide_banner', '-loglevel', 'error', '-ss', '%.4f' % start, '-i', str(path), '-vf', ('crop=iw*%g:ih*%g:iw*%g:ih*%g,' % (crop[0], crop[0], crop[1], crop[2]) if crop else '') + 'scale=%d:%d:flags=lanczos:in_color_matrix=bt709:in_range=tv' % (w, h), '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)

    def next(self):
        for _ in range(self.speed):
            b = self.p.stdout.read(self.w * self.h * 3) if self.p else b''
            if len(b) == self.w * self.h * 3: self.last = np.frombuffer(b, np.uint8).reshape(self.h, self.w, 3)
        return self.last if self.last is not None else np.full((self.h, self.w, 3), 24, np.uint8)

    def close(self):
        if self.p: self.p.stdout.close(); self.p.kill(); self.p.wait()


def framed(x, q):
    """the picture smaller, on a dark, blurred copy of itself; leaves a strip below for the lettering"""
    h, w = x.shape[:2]; im = Image.fromarray(x); back = np.asarray(im.resize((48, 27), Image.BOX).filter(ImageFilter.GaussianBlur(2)).resize((w, h), Image.BICUBIC), np.float32) * .30; iw, ih = int(w * q) // 2 * 2, int(h * q) // 2 * 2; x0, y0 = (w - iw) // 2, int(h * .035)
    y = back.astype(np.uint8); y[y0:y0 + ih, x0:x0 + iw] = np.asarray(im.resize((iw, ih), Image.LANCZOS)); return y


def begin(i): return int(round(sum(s[1] for s in SHOTS[:i]) * BEAT))


def shoot(job):
    """one shot, finished with lettering, as a file of its own"""
    folder, i, s, out = job; name, beats, start, o = SHOTS[i]; w, h = int(W * s), int(H * s); n = begin(i + 1) - begin(i); a = Clip(folder / (name or '-') .__add__('.mp4') if name else folder / 'none', start, w, h, o.get('speed', 1), o.get('crop')); black = name is None
    mix = int(o.get('mix', 0) * BEAT); b = None
    if mix: pn, pb, ps, po = SHOTS[i - 1]; b = Clip(folder / (pn + '.mp4'), ps + pb * .5 * po.get('speed', 1), w, h, po.get('speed', 1), po.get('crop'))
    e = subprocess.Popen([FF, '-y', '-hide_banner', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '%dx%d' % (w, h), '-r', str(FPS), '-i', '-', '-vf', 'scale=out_color_matrix=bt709:out_range=tv,format=yuv420p', '-c:v', 'libx264', '-preset', 'ultrafast' if s == 1 else 'veryfast', '-crf', '6' if s == 1 else '16', '-threads', '2', '-g', '30', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', str(out)], stdin=subprocess.PIPE)
    first = begin(i); short = 0
    for k in range(n):
        x = np.zeros((h, w, 3), np.uint8) if black else a.next(); g = 1.
        if 'frame' in o: x = framed(x, o['frame'])
        if b and k < mix: u = ease(k / mix); x = x * np.float32(u) + b.next() * np.float32(1 - u)
        if 'fade' in o: g *= ease(k / (o['fade'] * BEAT))
        if 'out' in o: g *= ease((n - k) / (o['out'] * BEAT))
        board, dark = titles(first + k, s) if not black else (None, None)
        if g < 1 or dark is not None or board or 'flash' in o: x = x.astype(np.float32)
        if dark is not None: x *= (1 - dark)[..., None]
        if board: x = x * (1 - board.a[..., None]) + board.rgb
        if 'flash' in o: q = o['flash'] * max(0, 1 - k / 16) ** 2; x = x + (255 - x) * np.float32(q)
        if g < 1: x = x * np.float32(g)
        e.stdin.write((x if x.dtype == np.uint8 else np.clip(x + .5, 0, 255).astype(np.uint8)).tobytes())
    a.close(); b and b.close(); e.stdin.close(); e.wait(); return i, e.returncode


# ------------------------------------------------------------------ sound

INDEX = None
QUIET = ('ambient/', 'music/', 'records/', 'minecraft:sounds/ui')              # what the game adds of its own accord


def sound(ref):
    """a sound of the mod or the game, one channel, at our rate"""
    global INDEX
    def load():
        global INDEX
        space, path = ref.split(':', 1); p = ROOT / 'src/main/resources/assets' / space / path
        if not p.exists():
            mc = Path(os.environ['APPDATA']) / '.minecraft/assets'
            if INDEX is None: INDEX = json.loads((mc / 'indexes/17.json').read_text())['objects']
            e = INDEX.get(space + '/' + path)
            if e is None: return np.zeros(1)
            p = mc / 'objects' / e['hash'][:2] / e['hash']
        if not p.exists(): return np.zeros(1)
        with open(p, 'rb') as f: x, r = sf.read(f, always_2d=True)
        x = x.mean(1); n = int(len(x) * SR / r); return np.interp(np.arange(n) * r / SR, np.arange(len(x)), x)
    return made(ref, load)


def hear(folder, i, total):
    """the sounds of a shot, laid at its place"""
    name, beats, start, o = SHOTS[i]; p = folder / ((name or '-') + '.snd')
    if not p.exists(): return
    sp = o.get('speed', 1); a = int(round(start * FPS)); n = begin(i + 1) - begin(i); tail = 24; base = begin(i) * SR // FPS; ev = {}
    for l in p.read_text().splitlines():
        q = l.split()
        if q[0] == 'play': ev[q[2]] = dict(ref=q[3], loop=q[5] == '1', at=int(q[1]), end=None, pts=[])
        elif q[0] == 'at' and q[2] in ev: ev[q[2]]['pts'].append((int(q[1]), float(q[3]), float(q[4]), float(q[5])))
        elif q[0] == 'stop' and q[2] in ev: ev[q[2]]['end'] = int(q[1])
    for e in ev.values():
        if any(k in e['ref'] for k in QUIET) or not e['pts'] or max(g for _, g, _, _ in e['pts']) < .004: continue
        x = sound(e['ref']); f0 = max(e['at'], 0); f1 = e['end'] if e['end'] is not None and e['loop'] else 10 ** 6; lo, hi = max(f0, a), min(f1, a + (n + tail) * sp)
        if len(x) < 100 or hi <= lo: continue
        m = int((hi - lo) * SR / FPS / sp); fr = lo + np.arange(m) * FPS * sp / SR; t = np.array([q[0] for q in e['pts']], float); gain, pitch, pan = (np.interp(fr, t, [q[k] for q in e['pts']]) for k in (1, 2, 3))
        pos = (lo - f0) / FPS * SR + np.cumsum(pitch); pos -= pitch[0]
        if e['loop']: pos = pos % (len(x) - 1)
        k = np.minimum(pos.astype(int), len(x) - 2); y = np.where(pos < len(x) - 1, x[k] + (x[k + 1] - x[k]) * (pos - k), 0) * gain
        ramp = int(.008 * SR); y[:ramp] *= np.linspace(0, 1, min(ramp, m))[:len(y[:ramp])] if lo > f0 or e['loop'] else 1; over = m - int(n * SR / FPS)
        if over > 0: y[-over:] *= np.linspace(1, 0, over) ** 2
        ang = (pan * .75 + 1) * np.pi / 4; z = min(m, len(total) - base)
        if z > 0: total[base:base + z] += np.stack([y * np.cos(ang), y * np.sin(ang)], 1)[:z] * 1.3 * o.get('vol', 1.)


def loud(x):
    """momentary loudness, close to what broadcasters measure"""
    y = sosfilt(butter(2, 100 / (SR / 2), 'high', output='sos'), x, axis=0); y = y + .58 * sosfilt(butter(1, 1500 / (SR / 2), 'high', output='sos'), y, axis=0); w = int(.4 * SR); c = np.cumsum(np.pad((y ** 2).sum(1), (w // 2 + 1, w - w // 2 - 1), 'edge')); return np.maximum((c[w:] - c[:-w]) / w, 0)[:len(x)]


def soundtrack(folder, music, out):
    n = FRAMES * SR // FPS; fx = np.zeros((n, 2)); m, r = sf.read(music, always_2d=True); assert r == SR; m = np.vstack([m, np.zeros((max(0, n - len(m)), 2))])[:n]
    for i in range(len(SHOTS)): hear(folder, i, fx)
    fx = sosfilt(butter(2, 45 / (SR / 2), 'high', output='sos'), fx, axis=0)
    # the loudest effects are pressed together, and the music makes a little room for them
    e = np.sqrt(np.maximum(loud(fx), 1e-10)); ref = np.percentile(e[e > 1e-3], 80) if (e > 1e-3).any() else 1.; fx = fx * (1 / (1 + (e / (1.2 * ref)) ** 1.2) ** .45)[:, None]; e = np.sqrt(np.maximum(loud(fx), 1e-10)); room = 1 - .32 * np.clip(e / np.percentile(e, 97), 0, 1)
    goal = np.sqrt(loud(m)[loud(m) > 1e-5].mean()); fx *= .60 * goal / np.sqrt(loud(fx)[loud(fx) > 1e-5].mean()); x = m * room[:, None] + fx
    # loudness as the video sites want it, then a limiter that looks ahead
    p = loud(x); p = p[p > 1e-7]; p = p[p > p.mean() * .1]; x *= 10 ** ((-14 - (-.691 + 10 * np.log10(p.mean()))) / 20); top = .84; pk = np.abs(x).max(1); w = 240; k = len(pk) // w; blk = pk[:k * w].reshape(k, w).max(1); blk = np.maximum(np.maximum(blk, np.roll(blk, -1)), np.roll(blk, 1)); g = np.minimum(1, top / np.maximum(blk, 1e-6)); q = np.empty(k); v = 1.
    for i, a in enumerate(g): v = min(a, v + (1 - v) * .06); q[i] = v
    x *= np.interp(np.arange(n), (np.arange(k) + .5) * w, q)[:, None]; end = int(1.5 * SR); x[-end:] *= np.linspace(1, 0, end)[:, None] ** 1.3; sf.write(out, np.clip(x, -.97, .97), SR, subtype='PCM_24'); return np.abs(x).max()


def stills(folder, out, s=.25):
    ims = []
    for i, (name, beats, start, o) in enumerate(SHOTS):
        if name is None: continue
        n = begin(i + 1) - begin(i)
        for u in ((.5,) if beats < 5 else (.2, .8)):
            k = int(n * u); c = Clip(folder / (name + '.mp4'), start + k * o.get('speed', 1) / FPS, int(W * s), int(H * s), 1, o.get('crop')); x = c.next(); c.close(); x = (framed(x, o['frame']) if 'frame' in o else x).astype(np.float32); board, dark = titles(begin(i) + k, s)
            if dark is not None: x *= (1 - dark)[..., None]
            if board: x = x * (1 - board.a[..., None]) + board.rgb
            ims.append(np.clip(x, 0, 255).astype(np.uint8))
    cols = 6; rows = -(-len(ims) // cols); h, w = ims[0].shape[:2]; sheet = np.zeros((rows * (h + 4), cols * (w + 4), 3), np.uint8)
    for k, im in enumerate(ims): y, x = k // cols * (h + 4), k % cols * (w + 4); sheet[y:y + h, x:x + w] = im
    Image.fromarray(sheet).save(out); print(len(ims), 'pictures')


if __name__ == '__main__':
    folder, music, out = Path(sys.argv[1]), sys.argv[2], sys.argv[3]; mode = sys.argv[4] if len(sys.argv) > 4 else ''
    print('%d beats, %.1f s; missing: %s' % (BEATS, FRAMES / FPS, ' '.join(s[0] for s in SHOTS if s[0] and not (folder / (s[0] + '.mp4')).exists()) or 'none'))
    if mode == 'stills': stills(folder, out); sys.exit()
    s = 1 / 3 if mode == 'draft' else 1; work = folder.parent / ('cut_draft' if mode == 'draft' else 'cut'); work.mkdir(exist_ok=True)
    print('peak %.2f' % soundtrack(folder, music, work / 'sound.wav'))
    with ProcessPoolExecutor(6) as pool: bad = [i for i, c in pool.map(shoot, [(folder, i, s, work / ('%02d.mp4' % i)) for i in range(len(SHOTS))]) if c]
    assert not bad, bad
    (work / 'list.txt').write_text(''.join("file '%02d.mp4'\n" % i for i in range(len(SHOTS))))
    subprocess.run([FF, '-y', '-hide_banner', '-loglevel', 'error', '-f', 'concat', '-i', str(work / 'list.txt'), '-i', str(work / 'sound.wav'), '-map', '0:v', '-map', '1:a', '-map_metadata', '-1', '-c:v', 'libx264', '-preset', 'veryfast' if mode == 'draft' else 'medium', '-crf', '20' if mode == 'draft' else '17', '-maxrate', '24M', '-bufsize', '48M', '-profile:v', 'high', '-pix_fmt', 'yuv420p', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709',
                    '-c:a', 'aac', '-b:a', '320k', '-movflags', '+faststart', '-shortest', out], check=True)
    print(out, '%.1f MB' % (os.path.getsize(out) / 1e6))
