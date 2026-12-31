"""Composes and plays the music of the trailer: everything is calculated here, nothing is sampled. 120 beats a minute, one bar is two seconds.
usage: trailer_music.py out.wav [buses.npz]   (stereo, 48 kHz; with a second name the played parts are kept there, and only mixed again if they exist)"""
import os, sys
import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfilt, fftconvolve

SR = 48000; BEAT = .5; BAR = 2.; R = np.random.default_rng(42)
BARS = 55; N = int((BARS * BAR + 3) * SR)
bus = {k: np.zeros((N, 2)) for k in ('pad', 'keys', 'str', 'bass', 'lead', 'drum', 'fx')}
midi = lambda n: 440 * 2 ** ((n - 69) / 12)
NOTE = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 10}            # B is B flat, as in D minor
CHORD = {'Dm': (50, [62, 65, 69]), 'Bb': (46, [62, 65, 70]), 'F': (53, [60, 65, 69]), 'C': (48, [60, 64, 67]), 'Gm': (55, [62, 67, 70]), 'A': (45, [61, 64, 69]), 'Am': (45, [60, 64, 69])}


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


kept = len(sys.argv) > 2 and os.path.exists(sys.argv[2])
if kept:
    with np.load(sys.argv[2]) as z: bus = {k: z[k].astype(float) for k in z.files}
else:
    # ---------------------------------------------------------------- the piece
    bar = lambda b, beat=0.: b * BAR + beat * BEAT
    MOTIF = [(0, 74, 1.5), (1.5, 72, .5), (2, 69, 2), (4, 70, 1.5), (5.5, 69, .5), (6, 65, 2), (8, 69, 1.5), (9.5, 70, .5), (10, 72, 1.5), (11.5, 74, .5), (12, 76, 2), (14, 72, 2)]     # four bars over Dm Bb F C
    HIGH = [(0, 77, 1), (1, 76, .5), (1.5, 74, 1.5), (3, 72, 1), (4, 74, 1.5), (5.5, 77, .5), (6, 81, 2), (8, 79, 1), (9, 77, .5), (9.5, 76, 1.5), (11, 72, 1), (12, 76, 1.5), (13.5, 79, .5), (14, 76, 2)]
    FOUR = ['Dm', 'Bb', 'F', 'C']


    def ostinato(b, ch, gain, cut, steps=16, up=0):
        root, notes = CHORD[ch]; seq = [notes[0], notes[2], notes[1], notes[2], notes[0] + 12, notes[2], notes[1], notes[2]]
        for i in range(steps): stab(bar(b, i * 4 / steps), seq[i % 8] + up, .19, gain * (1.15 if i % 4 == 0 else .8), .55 * (1 if i % 2 else -1), cut)


    def groove(b, ch, gain=1., full=True):
        root = CHORD[ch][0] - 12
        if root < 34: root += 12
        for k in ((0, 1.5, 2, 3.5) if b % 2 else (0, 1, 2, 2.75)) if full else (0, 2): kick(bar(b, k), gain)
        for k in (1, 3) if full else (2,): snare(bar(b, k), gain)
        for i in range(16):
            if i % 4 != 0 or not full: hat(bar(b, i / 4), gain * (.9 if i % 4 == 2 else .45), i % 8 == 6, .3 if i % 2 else -.3)
        for i in range(8): bass(bar(b, i / 2), root + (12 if i in (3, 6) else 0), .235, gain * (1 if i % 2 == 0 else .85), .55)


    # A: morning, bars 0-3
    pad(0, [38, 50, 57], 4.2, .9, 700, 2.4); pad(bar(2), [46, 53, 58, 62], 4, .9, 900, 1.); choir(bar(1), [62, 69], 5.4, .35)
    for at, n, d in MOTIF[:6]: key(1 + at * BEAT, n, 2.6, .8, -.15); key(1 + at * BEAT, n - 12, 2.6, .35, .15)
    for i, n in enumerate((86, 81, 84, 89)): bell(4.5 + i * .75, n, .45, (-1) ** i * .5)
    reverse(bar(4), 1.8, .8)
    # B: the book and the forge, bars 4-9
    boom(bar(4), .55)
    for b in range(4, 10):
        ch = ['Dm', 'Dm', 'Bb', 'Bb', 'Gm', 'A'][b - 4]; ostinato(b, ch, .55 + .07 * (b - 4), 700 + 230 * (b - 4), 8 if b < 6 else 16); pad(bar(b), CHORD[ch][1], 1.9, .5, 800, .3, .5)
        if b >= 6:
            for k in (0, 1.5, 2, 3) if b % 2 else (0, 2): drum(bar(b, k), .62 + .05 * (b - 6), 62 if k in (0, 2) else 84)
            bass(bar(b), CHORD[ch][0] - 12 + (12 if CHORD[ch][0] < 46 else 0), 1.9, .5, .25)
    for at, n, d in MOTIF[:3]: key(bar(4) + at * BEAT, n, 2.2, .55)
    riser(bar(10), 1.9, .6); reverse(bar(10), 1.2)
    # C: the workshop and the first good suit, bars 10-14
    boom(bar(10), .8); braam(bar(10), 38, 1.9, .55)
    for b in range(10, 15):
        ch = ['Dm', 'F', 'C', 'Gm', 'A'][b - 10]; last = b == 14
        if not last or True: ostinato(b, ch, .95 + .05 * (b - 10), 1700 + 450 * (b - 10), 16 if not last else 12)
        pad(bar(b), CHORD[ch][1] + [CHORD[ch][0]], 1.9 if not last else 1.2, .7, 1200 + 300 * (b - 10), .15, .4)
        for i in range(8 if not last else 6): bass(bar(b, i / 2), CHORD[ch][0] - (12 if CHORD[ch][0] > 47 else 0), .22, .62, .4)
        for k in (0, 1, 2, 3) if not last else (0, 1, 2): kick(bar(b, k), .7)
        for k in (1.5, 2.75, 3.5): drum(bar(b, k), .5 if not last else 0, 90)
        if b >= 12:
            for i in range(16 if b == 13 else 8 if b == 12 else 24):
                at = bar(b, i / 4 if b == 13 else i / 2 if b == 12 else i / 8)
                if at < bar(14, 3): snare(at, .18 + .5 * ((at - bar(12)) / 6) ** 1.6)
    for at, n in ((0, 62), (2, 65), (4, 67), (6, 69), (8, 72), (10, 74), (12, 76)): brass(bar(11) + at * BEAT, n, .9, .32 + .02 * at, 0, .5)
    riser(bar(14, 3), 5.4, 1.1)
    # D: up, bars 15-27 (the last beat before it is silence)
    braam(bar(15), 38, 1.9, 1.); boom(bar(15), 1.1); crash(bar(15), 1.2)
    for b in range(15, 28):
        ch = FOUR[(b - 15) % 4]; groove(b, ch, .95 if b < 27 else .9); ostinato(b, ch, .75, 3400); pad(bar(b), CHORD[ch][1] + [CHORD[ch][1][0] + 12], 1.95, .85, 2600, .05, .3)
        if (b - 15) % 4 == 0 and b > 15: crash(bar(b), .8); boom(bar(b), .4)
    for rep, start in enumerate((15, 19, 23)):
        for at, n, d in (MOTIF if rep != 1 else HIGH):
            if start * 2 + at * BEAT >= 27 * 2 - .01 + BAR: continue
            brass(bar(start) + at * BEAT, n, d * BEAT * .92, .62, -.12, .85); brass(bar(start) + at * BEAT, n - 12, d * BEAT * .92, .36, .18, .6)
            if rep == 2: brass(bar(start) + at * BEAT, n + (-5 if n % 12 in (9, 4) else -4 if n % 12 in (2, 7) else -3), d * BEAT * .9, .26, .4, .6)
    for k in (2, 2.5, 3, 3.25, 3.5, 3.75): snare(bar(27, k), .5)
    reverse(bar(28), 1.4)
    # E: heavy and slow, bars 28-33
    for b in range(28, 34):
        ch = ['Dm', 'Bb', 'Gm', 'Dm', 'Bb', 'A'][b - 28]; root = CHORD[ch][0]; braam(bar(b), root - (12 if root > 46 else 0), 1.9, .8); boom(bar(b), .7); drum(bar(b, 1.5), .7, 72); drum(bar(b, 2), .9, 60); snare(bar(b, 2), .75); drum(bar(b, 3.25), .6, 88); drum(bar(b, 3.5), .7, 72)
        ostinato(b, ch, .6, 1500 + 200 * (b - 28), 16); pad(bar(b), CHORD[ch][1], 1.95, .7, 1500, .05, .3); bass(bar(b), root - (12 if root > 46 else 0), 1.8, .75, .6)
        for i in range(8): hat(bar(b, i / 2 + .25), .6, False, .4)
    for at, n, d in ((0, 62, 2), (2, 65, 2), (4, 70, 3), (7, 69, 1), (8, 67, 2), (10, 70, 2), (12, 69, 4), (16, 74, 2), (18, 70, 2), (20, 73, 1.5), (21.5, 76, 2)): brass(bar(28) + at * BEAT, n, d * BEAT * .92, .5, 0, .6)
    reverse(bar(34), 1.8, 1.2)
    # F: out of the air, bars 34-38
    boom(bar(34), .9)
    for b, ch in zip(range(34, 39), ('Bb', 'F', 'C', 'Dm', 'Dm')):
        pad(bar(b), CHORD[ch][1] + [CHORD[ch][1][1] + 12, CHORD[ch][0]], 2.1, 1.15, 1900, .5, 1.); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]], 2., .8)
        for i in range(8): bell(bar(b, i / 2), [CHORD[ch][1][0] + 12, CHORD[ch][1][2] + 12, CHORD[ch][1][1] + 24, CHORD[ch][1][2] + 12][i % 4], .30, (-1) ** i * .6)
    for at, n, d in HIGH[:9]: key(bar(34) + at * BEAT, n, 2.6, .7, .1); key(bar(34) + at * BEAT, n - 12, 2.6, .4, -.1)
    riser(bar(39), 4., 1.1)
    for i in range(16): snare(bar(38, i / 4), .1 + .4 * (i / 15) ** 2)
    # G: the ship and the Moon, bars 39-49
    braam(bar(39), 38, 1.9, 1.); boom(bar(39), 1.1); crash(bar(39), 1.2)
    for b in range(39, 50):
        moon = 45 <= b < 47; ch = FOUR[(b - 39) % 4]
        if moon:
            pad(bar(b), CHORD[ch][1] + [CHORD[ch][0]], 2., 1.1, 1800, .1, .6); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]], 2., .9); kick(bar(b), .7); drum(bar(b, 2), .5, 60); ostinato(b, ch, .4, 1500, 8)
            for i in range(8): bell(bar(b, i / 2), [CHORD[ch][1][0] + 12, CHORD[ch][1][2] + 12, CHORD[ch][1][1] + 24, CHORD[ch][1][2] + 12][i % 4], .35, (-1) ** i * .6)
        else:
            groove(b, ch, 1.); ostinato(b, ch, .85, 3800, 16, 12 if b >= 47 else 0); pad(bar(b), CHORD[ch][1] + [CHORD[ch][1][0] + 12], 1.95, .95, 3000, .05, .3); choir(bar(b), [CHORD[ch][1][0] + 12, CHORD[ch][1][2]], 1.9, .5)
        if b in (43, 47): crash(bar(b), 1.); boom(bar(b), .7)
    for start, tune in ((39, HIGH), (43, MOTIF), (47, HIGH)):
        for at, n, d in tune:
            b = start + at / 4
            if b >= 50 or 45 <= b < 47: continue
            brass(bar(start) + at * BEAT, n, d * BEAT * .92, .64, -.12, .9); brass(bar(start) + at * BEAT, n - 12, d * BEAT * .92, .40, .18, .65)
    for i in range(16): snare(bar(49, i / 4), .15 + .4 * (i / 15) ** 2)
    # H: the name, bars 50-54
    braam(bar(50), 38, 2.6, 1.1); boom(bar(50), 1.2); crash(bar(50), 1.3)
    pad(bar(50), [50, 57, 62, 65, 69], 4.4, 1.3, 2200, .03, 2.); pad(bar(52), [46, 53, 58, 62, 65], 2.4, 1.1, 1600, .4, 1.5); pad(bar(53), [50, 57, 62, 66, 69], 2.6, 1.2, 1500, .5, 2.6); choir(bar(50), [74, 69], 6.5, .8)
    for at, n, d in MOTIF[:5]: key(bar(50.5) + at * BEAT, n, 3., .95, -.1); key(bar(50.5) + at * BEAT, n - 12, 3., .45, .15)
    for i, n in enumerate((62, 66, 69, 74, 78, 81, 86)): key(bar(53) + i * .125, n, 3.4, .7, i / 6 - .5)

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
sf.write(sys.argv[1], mix * .92, SR, subtype='PCM_24')
for b in range(0, BARS, 3): s = mix[int(b * BAR * SR):int((b + 3) * BAR * SR)]; print(b, 'rms %.1f dB peak %.2f' % (20 * np.log10(np.sqrt((s ** 2).mean()) + 1e-9), np.abs(s).max()))
