"""Composes and plays the music of the trailer: everything is calculated here, nothing is sampled. 120 beats a minute, one bar is two seconds.
It is bright for as long as nothing is wrong. When the other Earth shows up the same tune comes back in minor, and in the end it finds its way home.
usage: trailer_music.py out.wav [buses.npz]   (stereo, 48 kHz; with a second name the played parts are kept there, and only mixed again if they exist)"""
import os, sys
import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfilt, fftconvolve

SR = 48000; BEAT = .5; BAR = 2.; R = np.random.default_rng(42)
BARS = 62; N = int((BARS * BAR + 3) * SR)
bus = {k: np.zeros((N, 2)) for k in ('pad', 'keys', 'str', 'bass', 'lead', 'drum', 'fx')}
midi = lambda n: 440 * 2 ** ((n - 69) / 12)
NOTE = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 10}            # B is B flat, as in D minor
CHORD = {'D': (50, [62, 66, 69]), 'A7': (45, [61, 64, 67]), 'Bm': (47, [62, 66, 71]), 'G': (43, [62, 67, 71]), 'Em': (52, [59, 64, 67]), 'F#m': (54, [61, 66, 69]), 'Dm': (50, [62, 65, 69]), 'Bb': (46, [62, 65, 70]), 'F': (53, [60, 65, 69]), 'C': (48, [60, 64, 67]), 'Gm': (55, [62, 67, 70]), 'A': (45, [61, 64, 69]), 'Am': (45, [60, 64, 69])}


def f(x, kind, hz, order=2): return sosfilt(butter(order, np.array(hz) / (SR / 2), kind, output='sos'), x, axis=0)
def t(d): return np.arange(int(d * SR)) / SR
def noise(d): return R.normal(0, 1, int(d * SR))
def saw(p): return 2 * (p % 1) - 1


def put(name, at, x, gain=1., pan=0.):
    i = int(round(at * SR))
    if x.ndim == 1: a = (pan + 1) * np.pi / 4; x = np.stack([x * np.cos(a), x * np.sin(a)], 1) * 1.2
    n = min(len(x), N - i)
    if n > 0: bus[name][i:i + n] += x[:n] * gain


def adsr(n, a, r, s=1.):
    e = np.ones(n) * s; k = min(n, max(1, int(a * SR))); e[:k] = np.linspace(0, 1, k) ** 1.4 * s; k = min(n, max(1, int(r * SR))); e[-k:] *= np.linspace(1, 0, k) ** 1.5
    return e


def decay(n, tau, a=.003):
    x = np.arange(n) / SR; return np.clip(x / a, 0, 1) * np.exp(-x / tau)


def swept(x, lo, hi, curve):
    """a low pass whose corner moves: a few fixed filters, blended"""
    c = np.geomspace(lo, hi, 7); y = np.stack([f(x, 'low', k) for k in c]); pos = np.clip(curve, 0, 1) * 6; i = np.minimum(pos.astype(int), 5); w = pos - i; k = np.arange(len(x))
    return y[i, k] * (1 - w) + y[i + 1, k] * w


# ---------------------------------------------------------------- instruments
def pad(at, notes, d, gain=1., bright=1400, a=.7, r=1.2):
    x = t(d + r); out = np.zeros((len(x), 2))
    for n in notes:
        for v in range(6):
            h = midi(n) * 2 ** (R.normal(0, .07) / 12); y = saw(h * x + R.random()) * (1 + .15 * np.sin(2 * np.pi * R.uniform(.1, .3) * x + R.random() * 6)); p = (v / 5 - .5) * 1.5; k = (p + 1) * np.pi / 4
            out += np.stack([y * np.cos(k), y * np.sin(k)], 1)
    out = f(f(out, 'low', bright), 'high', 140) * adsr(len(x), a, r)[:, None]; put('pad', at, out, .018 * gain)


def choir(at, notes, d, gain=1.):
    x = t(d + 1.6); out = np.zeros((len(x), 2))
    for n in notes:
        for v in range(4):
            vib = np.cumsum(midi(n) * 2 ** (R.normal(0, .05) / 12) * (1 + .0045 * np.sin(2 * np.pi * R.uniform(4.6, 5.6) * x + R.random() * 6))) / SR
            y = saw(vib); y = f(y, 'band', [560, 820]) * 1.5 + f(y, 'band', [1050, 1350]) + .4 * f(y, 'band', [2500, 3100]); k = (v / 3 * 1.4 + .3) * np.pi / 4; out += np.stack([y * np.cos(k), y * np.sin(k)], 1)
    put('pad', at, out * adsr(len(x), .9, 1.6)[:, None], .035 * gain)


def key(at, n, d=2.2, gain=1., pan=0.):
    x = t(d); h = midi(n); y = sum(np.sin(2 * np.pi * h * k * np.sqrt(1 + .0004 * k * k) * x) * a * np.exp(-x * (1.1 + .75 * k)) for k, a in ((1, 1), (2, .55), (3, .28), (4, .16), (5, .09), (6, .05)))
    y += f(noise(d), 'band', [1200, 3800]) * np.exp(-x / .012) * .05; put('keys', at, y * adsr(len(x), .002, .3), .16 * gain, pan)


def bell(at, n, gain=1., pan=0.):
    x = t(3.2); h = midi(n); y = np.sin(2 * np.pi * h * x + 2.2 * np.exp(-x / .5) * np.sin(2 * np.pi * h * 3.01 * x)) * np.exp(-x / .9) + .3 * np.sin(2 * np.pi * h * 2.004 * x) * np.exp(-x / .5)
    put('keys', at, y * adsr(len(x), .002, .5), .075 * gain, pan)


def stab(at, n, d=.2, gain=1., pan=0., cut=2400):
    x = t(d); y = sum(saw(midi(n) * 2 ** (k / 12) * x + R.random()) for k in (-.08, -.03, .04, .09)); y = f(y, 'low', cut) * decay(len(x), d * .5, .006) * adsr(len(x), .002, .03); put('str', at, y, .055 * gain, pan)


def bass(at, n, d, gain=1., growl=.5):
    x = t(d); h = midi(n); y = np.sin(2 * np.pi * h * x) * .9 + np.tanh(2.2 * f(saw(h * 2 * x) + saw(h * 2.008 * x + .3), 'low', 420)) * growl; put('bass', at, y * adsr(len(x), .006, .05), .26 * gain)


def brass(at, n, d, gain=1., pan=0., open_=.8):
    x = t(d + .25); vib = 1 + .004 * np.sin(2 * np.pi * 5.1 * x) * np.clip(x / .5 - .4, 0, 1); y = np.zeros(len(x))
    for k in (-.11, -.05, 0, .06, .12): y += saw(np.cumsum(midi(n) * 2 ** (k / 12) * vib) / SR + R.random())
    c = np.clip(x / .09, 0, 1) * (open_ - .25 * np.clip((x - .1) / d, 0, 1)); y = np.tanh(swept(y, 260, 5200, c) * .5); put('lead', at, y * adsr(len(x), .018, .25), .15 * gain, pan)


def braam(at, n, d=1.8, gain=1.):
    x = t(d); y = sum(saw(midi(n + o) * 2 ** (k / 12) * x + R.random()) * a for o, a in ((0, 1), (12, .7), (19, .3)) for k in (-.12, -.04, .05, .13)); y = np.tanh(swept(y, 180, 2600, np.clip(x / .06, 0, 1) * np.exp(-x / .55) * .9) * .9)
    y += .8 * np.sin(2 * np.pi * midi(n) * x); put('fx', at, y * decay(len(x), .75, .012) * adsr(len(x), .004, .4), .30 * gain)


def kick(at, gain=1.):
    x = t(.42); y = np.sin(2 * np.pi * np.cumsum(47 + 150 * np.exp(-x / .028)) / SR) * np.exp(-x / .15); y += f(noise(.42), 'high', 2500) * np.exp(-x / .004) * .25; put('drum', at, np.tanh(1.7 * y) * adsr(len(x), .001, .05), .62 * gain)


def snare(at, gain=1.):
    x = t(.5); y = f(noise(.5), 'band', [900, 9000]) * np.exp(-x / .11) * .5 + np.sin(2 * np.pi * np.cumsum(185 + 90 * np.exp(-x / .02)) / SR) * np.exp(-x / .09) * .7; put('drum', at, np.tanh(1.5 * y) * adsr(len(x), .001, .1), .40 * gain)


def hat(at, gain=1., long_=False, pan=.25):
    d = .28 if long_ else .06; x = t(d + .05); put('drum', at, f(noise(d + .05), 'high', 7200) * np.exp(-x / (d * .4)) * adsr(len(x), .001, .02), .075 * gain, pan)


def drum(at, gain=1., hz=64):
    x = t(1.1); y = np.sin(2 * np.pi * np.cumsum(hz * (1 + 1.1 * np.exp(-x / .03))) / SR) * np.exp(-x / .28) + f(noise(1.1), 'low', 900) * np.exp(-x / .05) * .35; put('drum', at, np.tanh(1.4 * y) * adsr(len(x), .001, .2), .50 * gain, R.uniform(-.3, .3))


def boom(at, gain=1.):
    x = t(3.4); y = np.sin(2 * np.pi * np.cumsum(30 + 60 * np.exp(-x / .16)) / SR) * np.exp(-x / 1.0); s = np.stack([f(noise(3.4), 'low', 1500) * np.exp(-x / .35) for _ in '12'], 1) * .4
    put('fx', at, (np.tanh(1.6 * y)[:, None] + s) * adsr(len(x), .001, .6)[:, None], .62 * gain)


def crash(at, gain=1.):
    x = t(3.); put('fx', at, np.stack([f(noise(3.), 'high', 3600) * np.exp(-x / .8) for _ in '12'], 1) * adsr(len(x), .002, .5)[:, None], .10 * gain)


def riser(end, d, gain=1.):
    x = t(d); u = x / d; w = np.stack([swept(noise(d), 300, 9000, u ** 1.5) for _ in '12'], 1) * (u ** 2.2)[:, None] * .55; p = np.cumsum(110 * 2 ** (u ** 1.6 * 3)) / SR; y = f(saw(p) + saw(p * 1.009), 'low', 5000) * u ** 2.6 * .30
    out = (w + y[:, None]) * adsr(len(x), .05, .015)[:, None]; put('fx', end - d, out, .30 * gain)


def reverse(end, d=1.6, gain=1.):
    x = t(d); put('fx', end - d, np.stack([f(noise(d), 'high', 2500) for _ in '12'], 1) * (np.exp((x - d) / .35) * adsr(len(x), .01, .01))[:, None], .16 * gain)


def pluck(at, n, gain=1., pan=0.):
    """a short, glassy string, for the bright half"""
    x = t(.7); h = midi(n); y = sum(np.sin(2 * np.pi * h * k * x + .3 * k) * a * np.exp(-x * (5 + 4 * k)) for k, a in ((1, 1), (2, .7), (3, .45), (4, .3), (5, .2), (7, .1))); put('keys', at, y * adsr(len(x), .002, .1), .13 * gain, pan); put('keys', at + .375, y * adsr(len(x), .002, .1), .04 * gain, -pan)


def clap(at, gain=1.):
    x = t(.3); y = sum(np.where(x >= d, np.exp(-np.maximum(x - d, 0) / (.012 if d < .02 else .07)), 0) for d in (0, .011, .022)) * f(noise(.3), 'band', [1100, 6500]); put('drum', at, y * adsr(len(x), .001, .05), .22 * gain, .08)


def tick(at, gain=1., pan=0., high=True):
    """a clock"""
    x = t(.12); h = 2300 if high else 1700; put('keys', at, (np.sin(2 * np.pi * h * x) * np.exp(-x / .012) + f(noise(.12), 'band', [2500, 7000]) * np.exp(-x / .006) * .8) * adsr(len(x), .001, .02), .09 * gain, pan)


def drone(at, n, d, gain=1.):
    """something very large, far down"""
    x = t(d); out = np.zeros((len(x), 2))
    for k in (-.14, -.05, .06, .13):
        for o, a in ((0, 1.), (12, .5), (18, .10)):
            y = saw(midi(n + o) * 2 ** (k / 12) * x + R.random()) * a * (1 + .35 * np.sin(2 * np.pi * R.uniform(.07, .2) * x + R.random() * 6)); p = R.uniform(.3, 1.3) * np.pi / 4; out += np.stack([y * np.cos(p), y * np.sin(p)], 1)
    put('pad', at, f(out, 'low', 420) * adsr(len(x), min(1.5, d * .3), min(2., d * .3))[:, None], .075 * gain)


def groan(at, n, to, d, gain=1.):
    """metal under load: a tone that bends downwards"""
    x = t(d); u = x / d; p = np.cumsum(midi(n) * 2 ** ((to - n) / 12 * u ** .7)) / SR; y = np.tanh(3 * f(saw(p) + saw(p * 1.013) + .6 * np.sin(2 * np.pi * p * 2.76), 'band', [90, 1500])); put('fx', at, y * np.sin(np.pi * np.clip(u, 0, 1)) ** .7, .13 * gain, R.uniform(-.4, .4))


kept = len(sys.argv) > 2 and os.path.exists(sys.argv[2])
if kept:
    with np.load(sys.argv[2]) as z: bus = {k: z[k].astype(float) for k in z.files}
else:
    # ---------------------------------------------------------------- the piece
    bar = lambda b, beat=0.: b * BAR + beat * BEAT
    # the tune, four bars: beat, note, length; over D A Bm G, and the same over Dm Bb Gm A
    TUNE = [(0, 78, .75), (.75, 81, .75), (1.5, 78, .5), (2, 76, 1), (3, 74, 1), (4, 76, 1.5), (5.5, 73, .5), (6, 76, 2), (8, 74, .75), (8.75, 78, .75), (9.5, 74, .5), (10, 71, 1), (11, 74, 1), (12, 71, 1), (13, 74, 1), (14, 79, 1), (15, 78, .5), (15.5, 76, .5)]
    UP = [(0, 81, 1.5), (1.5, 86, .5), (2, 85, 1), (3, 81, 1), (4, 81, 1.5), (5.5, 76, .5), (6, 79, 1), (7, 76, 1), (8, 78, 1.5), (9.5, 83, .5), (10, 81, 1), (11, 78, 1), (12, 79, 1), (13, 78, .5), (13.5, 76, .5), (14, 74, 1), (15, 76, 1)]
    DARK = [(0, 77, 1.5), (1.5, 81, 1.5), (3, 77, 1), (4, 76, 1), (5, 74, 3), (8, 74, 1.5), (9.5, 77, 1.5), (11, 74, 1), (12, 73, 1), (13, 76, 1), (14, 69, 2)]
    BRIGHT, NIGHT = ['D', 'A7', 'Bm', 'G'], ['Dm', 'Bb', 'Gm', 'A']


    def low_of(ch):
        r = CHORD[ch][0] - 12
        return r + 12 if r < 33 else r


    def sparkle(b, ch, gain, up=12):
        notes = CHORD[ch][1]; seq = [notes[0], notes[1], notes[2], notes[1] + 12, notes[2], notes[0] + 12, notes[1], notes[2]]
        for i in range(16):
            if i % 8 != 5: pluck(bar(b, i / 4), seq[i % 8] + up, gain * (1.1 if i % 4 == 0 else .7), .6 if i % 2 else -.6)


    def sunny(b, ch, gain=1., full=True):
        root = low_of(ch)
        for k in ((0, 1, 2, 3) if full else (0, 2)): kick(bar(b, k), .85 * gain)
        for k in (1, 3): clap(bar(b, k), gain); snare(bar(b, k), .35 * gain)
        for i in range(8): hat(bar(b, i / 2 + .25), gain * .8, i == 7, .3 if i % 2 else -.3)
        for k, d in ((0, .7), (.75, .7), (1.5, .45), (2, .7), (2.75, .7), (3.5, .45)): bass(bar(b, k), root + (12 if k in (1.5, 3.5) else 0), d * BEAT, gain, .35)
        for k in (0, .75, 1.5, 2.5, 3):
            for n in CHORD[ch][1]: stab(bar(b, k), n + 12, .16, .55 * gain, (n % 3 - 1) * .5, 3600)


    def storm(b, ch, gain=1., fast=True):
        """the dark half: big drums, low strings"""
        root, notes = CHORD[ch]; r = low_of(ch); seq = [0, 0, 12, 0, notes[1] - notes[0], 0, 12, 1]
        for i in range(16 if fast else 8): stab(bar(b, i / (4 if fast else 2)), root + seq[i % 8] + (0 if root > 47 else 12), .17, gain * (1.5 if i % 4 == 0 else .95), .5 if i % 2 else -.5, 1500)
        for k, g, h in ((0, 1., 54), (.75, .6, 72), (1.5, .75, 62), (2, .9, 54), (2.75, .6, 72), (3.25, .6, 80), (3.5, .75, 66)): drum(bar(b, k), g * gain, h)
        kick(bar(b), gain); snare(bar(b, 2), .6 * gain); bass(bar(b), r, 1.85, .8 * gain, .7)


    def ostinato(b, ch, gain, cut, steps=16, up=0):
        root, notes = CHORD[ch]; seq = [notes[0], notes[2], notes[1], notes[2], notes[0] + 12, notes[2], notes[1], notes[2]]
        for i in range(steps): stab(bar(b, i * 4 / steps), seq[i % 8] + up, .19, gain * (1.15 if i % 4 == 0 else .8), .55 * (1 if i % 2 else -1), cut)


    def sing(start, tune, gain, upto=99, third=False):
        for at, n, d in tune:
            if start + at / 4 >= upto: continue
            brass(bar(start) + at * BEAT, n, d * BEAT * .9, .55 * gain, -.12, .9); brass(bar(start) + at * BEAT, n - 12, d * BEAT * .9, .26 * gain, .2, .6)
            if third: brass(bar(start) + at * BEAT, n - (3 if n % 12 in (2, 9, 4, 7) else 4), d * BEAT * .9, .2 * gain, .4, .7)

    # A: a fine morning, bars 0-3
    for b, ch in zip(range(4), ('D', 'G', 'Bm', 'A7')):
        pad(bar(b), [CHORD[ch][0]] + CHORD[ch][1], 2.1, 1.0, 1500 + 300 * b, .5, .8); sparkle(b, ch, .35 + .2 * b)
        if b > 1:
            for k in (1, 3): clap(bar(b, k), .45 * (b - 1))
            for k in range(4): kick(bar(b, k), .35 * (b - 1))
    for at, n, d in TUNE[:5] + [(4, 74, 1.5), (5.5, 71, .5), (6, 74, 2)]: key(bar(0) + at * BEAT, n, 2.4, .8, -.1); key(bar(0) + at * BEAT, n - 12, 2.4, .35, .15)
    for i in range(12): snare(bar(3, 1 + i / 4), .08 + .35 * (i / 11) ** 2)
    riser(bar(4), 3., .7); reverse(bar(4), 1.2)
    # B: scratches, bars 4-7 · C: the robot, 8-13 · D: into the air, 14-17
    boom(bar(4), .6); crash(bar(4), 1.)
    for b in range(4, 18):
        ch = BRIGHT[b % 4]; robot = 8 <= b < 14
        sunny(b, ch, .9 if not robot else .72, not robot or b > 9); sparkle(b, ch, .6 if not robot else .9); pad(bar(b), CHORD[ch][1] + [CHORD[ch][0]], 1.95, .7 if not robot else .5, 2600, .05, .3)
        if b in (8, 14): crash(bar(b), .8)
    sing(4, TUNE, .85)
    for at, n, d in TUNE + [(16 + a, n, d) for a, n, d in TUNE[:8]]: key(bar(8) + at * BEAT, n, 1.4, .85, -.2); pluck(bar(8) + at * BEAT, n + 12, .55, .3)            # the robot has the tune to itself
    riser(bar(14), 1.9, .5); boom(bar(14), .7); sing(14, [(a - 8, n, d) for a, n, d in TUNE[8:]] + [(8 + a, n, d) for a, n, d in UP[:8]], 1., 18, True)
    # E: the cubes, bars 18-23 · the other Earths, 24-27
    crash(bar(18), 1.1); boom(bar(18), .9)
    for b in range(18, 24):
        ch = ['D', 'A7', 'Bm', 'G', 'D', 'A7'][b - 18]
        pad(bar(b), CHORD[ch][1] + [CHORD[ch][1][1] + 12, CHORD[ch][0]], 2.1, 1.15, 2300, .3, .9); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]], 2., .7); sparkle(b, ch, .55); kick(bar(b), .7); kick(bar(b, 2), .5); clap(bar(b, 3), .5); bass(bar(b), low_of(ch), 1.8, .7, .25)
        if b == 21: reverse(bar(22), 1.)
    sing(18, UP, .62, 22); sing(22, [(a, n, d) for a, n, d in TUNE[:8]], .7)
    for i in range(8): snare(bar(23, 2 + i / 4), .1 + .4 * (i / 7) ** 2)
    crash(bar(24), 1.1); boom(bar(24), .8)
    for b in range(24, 28):
        last = b == 27; ch = BRIGHT[b % 4]
        sunny(b, ch, 1.) if not last else [kick(bar(b, k), .85) for k in (0, 1)]
        if not last: sparkle(b, ch, .7)
        pad(bar(b), CHORD[ch][1] + [CHORD[ch][1][0] + 12], 1.95 if not last else 1.0, .95, 3000, .05, .3 if not last else .08)
    sing(24, UP, 1., 27.5, True)
    groan(bar(27, 1.5), 62, 38, 1.9, 1.5)                                            # the tune runs down like a clock
    # F: a light in the sky, bars 28-31
    boom(bar(28), 1.0); drone(bar(28), 26, 8.6, 1.3)
    for i in range(32): tick(bar(28, i / 2), .5 + .5 * (i / 31), .35 if i % 2 else -.35, i % 2 == 0)
    for b in (28, 29, 30, 31): drum(bar(b), .55 + .1 * (b - 28), 48); drum(bar(b, .5), .35 + .1 * (b - 28), 48)
    for at, n in ((1, 77), (3, 81), (5, 77), (6, 76), (7, 74)): key(bar(29) + (at - 1) * BEAT, n, 3.4, .75, -.1); key(bar(29) + (at - 1) * BEAT, n - 12, 3.4, .35, .2)
    choir(bar(30), [62, 63], 3.6, .5); choir(bar(31), [65, 69, 74], 1.6, .5); groan(bar(30), 45, 38, 3.2, .8); riser(bar(32), 3.8, 1.1)
    # G: it comes through, bars 32-35
    for b in range(32, 36):
        ch = NIGHT[b % 4]; r = low_of(ch); braam(bar(b), r, 1.95, 1.05); boom(bar(b), .9 if b == 32 else .5); drone(bar(b), r - 12 if r > 36 else r, 2.2, .8); ostinato(b, ch, .55 + .1 * (b - 32), 1000 + 250 * (b - 32), 8 if b < 34 else 16); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][1]], 2., .75)
        for k, g in ((2, .7), (3, .5), (3.5, .6)): drum(bar(b, k), g, 58)
    crash(bar(32), 1.2); reverse(bar(36), 1.6, 1.2)
    for i in range(12): drum(bar(35, 1 + i / 4), .25 + .5 * (i / 11), 70)
    # H: the ground lets go, bars 36-41 · I: away from here, 42-45
    for b in range(36, 46):
        ch = NIGHT[b % 4]; run = b >= 42; storm(b, ch, .95 if not run else 1.05); pad(bar(b), CHORD[ch][1] + [CHORD[ch][0]], 1.95, .7, 1300 + 120 * (b - 36), .05, .3); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]] + ([CHORD[ch][1][1] + 12] if run else []), 1.95, .6 + .04 * (b - 36))
        if b in (36, 40, 42): braam(bar(b), low_of(ch), 1.9, .9); crash(bar(b), 1.); boom(bar(b), .8)
        if run:
            for i in range(8): hat(bar(b, i / 2 + .25), .9, False, .4); kick(bar(b, i / 2), .45)
    sing(36, DARK, .95); sing(40, DARK, 1., 42); sing(42, [(a - 8, n + 12 if n < 75 else n, d) for a, n, d in DARK[5:]], .8, 44)
    for at, n in ((0, 74), (1, 76), (2, 77), (3, 79), (4, 81), (5, 82), (6, 84), (7, 85)): brass(bar(44) + at * BEAT, n, .46, .6 + .03 * at, -.1, .9); brass(bar(44) + at * BEAT, n - 12, .46, .45, .2, .7)
    for i in range(32): snare(bar(44, i / 4), .1 + .5 * (i / 31) ** 2)
    riser(bar(46), 3.9, 1.2)
    # J: two worlds, bars 46-52; they touch at bar 48
    boom(bar(46), 1.); drone(bar(46), 26, 4.4, 1.5); choir(bar(46), [62, 69, 74], 2., 1.); choir(bar(47), [63, 70, 75], 2., 1.15); pad(bar(46), [50, 57, 62], 2.1, .8, 900, .2, .4); pad(bar(47), [51, 58, 63], 1.9, 1., 1500, .1, .1); groan(bar(46, 2), 50, 39, 2.6, 1.1)
    for i in range(8): drum(bar(46, i), .35 + .07 * i, 46)
    riser(bar(48), 2.9, 1.3); reverse(bar(48), 1.6, 1.3)
    braam(bar(48), 26, 3.4, 1.5); braam(bar(48), 38, 3.0, 1.2); boom(bar(48), 1.8); crash(bar(48), 1.6); boom(bar(48, .5), .9)
    for b in range(48, 53):
        ch = ['Dm', 'Bb', 'Gm', 'A', 'A'][b - 48]; drone(bar(b), low_of(ch) - (12 if low_of(ch) > 36 else 0), 2.3, .9); pad(bar(b), CHORD[ch][1] + [CHORD[ch][0], CHORD[ch][1][0] + 12], 2.1, 1.3, 2000, .1, .6); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][1] + 12, CHORD[ch][1][2]], 2.1, 1.15)
        if b > 48: braam(bar(b), low_of(ch), 1.95, .7); drum(bar(b), .9, 50)
        if b < 52: drum(bar(b, 2.5), .6, 60); drum(bar(b, 3), .7, 54)
    sing(48, [(a, n, d) for a, n, d in DARK], .8)
    groan(bar(50), 57, 33, 4.5, .9); reverse(bar(53), 2.6, 1.2)
    # K: another morning, bars 53-56 · L: the name, 57-61
    for b, ch in zip(range(53, 57), BRIGHT):
        pad(bar(b), CHORD[ch][1] + [CHORD[ch][0]], 2.1, .7 + .15 * (b - 53), 1100 + 350 * (b - 53), .5, 1.); sparkle(b, ch, .2 + .15 * (b - 53))
        if b > 53: choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]], 2., .4)
    for at, n, d in TUNE: key(bar(53) + at * BEAT, n, 2.6, .95, -.1); key(bar(53) + at * BEAT, n - 12, 2.6, .4, .15)
    for i in range(14): snare(bar(56, .5 + i / 4), .06 + .36 * (i / 13) ** 2)
    riser(bar(57), 3.6, .9); reverse(bar(57), 1.4)
    boom(bar(57), 1.1); crash(bar(57), 1.3)
    for b in range(57, 60):
        ch = ('D', 'G', 'A7')[b - 57]; sunny(b, ch, .9, b < 59 or True); sparkle(b, ch, .7); pad(bar(b), CHORD[ch][1] + [CHORD[ch][1][0] + 12, CHORD[ch][0]], 2., 1.1, 2800, .05, .4); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]], 2., .7)
    sing(57, TUNE[:5] + [(4, 74, .75), (4.75, 79, .75), (5.5, 74, .5), (6, 78, 1), (7, 79, 1), (8, 76, 1.5), (9.5, 81, .5), (10, 79, 1), (11, 76, .5), (11.5, 73, .5)], 1., 60, True)
    boom(bar(60), 1.); crash(bar(60), 1.2); pad(bar(60), [38, 50, 57, 62, 66, 69, 74], 3., 1.3, 2400, .02, 2.4); choir(bar(60), [74, 69, 66], 3., .8); kick(bar(60), .9)
    for i, n in enumerate((62, 66, 69, 74, 78, 81, 86)): key(bar(60) + i * .125, n, 3.4, .8, i / 6 - .5)

# ---------------------------------------------------------------- the desk
if len(sys.argv) > 2 and not kept: np.savez(sys.argv[2], **{k: v.astype(np.float32) for k, v in bus.items()})
def hall(x, d, mix, low=6500):
    n = int(d * 1.6 * SR); u = np.arange(n) / SR; ir = np.stack([f(R.normal(0, 1, n), 'low', low) * np.exp(-u * 6.9 / d) * np.clip(u / .012, 0, 1) for _ in '12'], 1); ir = f(ir, 'high', 220); ir /= np.sqrt((ir ** 2).sum(0))
    return x + mix * np.stack([fftconvolve(x[:, c], ir[:, c])[:N] for c in (0, 1)], 1)


hits = np.zeros(N)                                       # the drums push everything else aside for a moment
e = np.abs(f(bus['drum'].sum(1), 'low', 120)); win = int(.012 * SR); e = np.convolve(e, np.ones(win) / win, 'same'); r = np.exp(-1 / (.11 * SR)); duck = np.empty(N); v = 0.
step = 48; es = e[:N // step * step].reshape(-1, step).max(1); ds = np.empty(len(es)); q = r ** step
for i, a in enumerate(es): v = max(a, v * q); ds[i] = v
duck = np.interp(np.arange(N), np.arange(len(ds)) * step, ds); duck = 1 / (1 + 2.6 * duck / (duck.max() + 1e-9))
low = lambda x, k: x - (1 - k) * f(x, 'low', 90, 1)            # less of the lowest octave
mix = (hall(bus['pad'], 2.8, .35) * duck[:, None] * 1.5 + hall(bus['keys'], 2.6, .5) * 1.1 + hall(bus['str'], 1.3, .28) * duck[:, None] ** .7 * 2.3 + f(low(bus['bass'], .5), 'high', 34) * duck[:, None] ** 1.3 * .62
       + hall(bus['lead'], 2.0, .32) * (duck[:, None] ** .4) * 2.1 + hall(low(bus['drum'], .55), .9, .10) * .72 + hall(low(bus['fx'], .5), 2.6, .22) * .62)
mix = mix + .35 * f(mix, 'high', 2600, 1)
mix = f(mix, 'high', 28); mix /= np.percentile(np.abs(mix), 99.9); mix = np.tanh(1.05 * mix) / np.tanh(1.05)
end = int((BARS * BAR + 1.6) * SR); mix = mix[:end]; k = int(2.2 * SR); mix[-k:] *= np.linspace(1, 0, k)[:, None] ** 1.4
sf.write(sys.argv[1], mix * .77, SR, subtype='PCM_24')
for b in range(0, BARS, 3): s = mix[int(b * BAR * SR):int((b + 3) * BAR * SR)]; print(b, 'rms %.1f dB peak %.2f' % (20 * np.log10(np.sqrt((s ** 2).mean()) + 1e-9), np.abs(s).max()))
