"""Synthesises every sound of the mod (mono Ogg Vorbis, so the game can position them) and writes sounds.json.

Whatever is heard often exists in several takes: the same machine, but each time the metal is struck a little differently, the
motor starts from another speed and the parts of the noise fall at slightly other moments. The game picks one at random and
the client never plays the same take twice running (see Mixer)."""
import json, os
import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfilt
import multiverse_sounds, workshop_sounds, liquid_sounds

SR = 44100
ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/resources/assets/orbitwright')
R = np.random.default_rng(1963)
J = np.random.default_rng(7)          # what differs between takes
TAKE = 0                             # the first take is the sound as it was designed
T = lambda d: np.arange(int(d * SR)) / SR
noise = lambda d: R.normal(0, 1, int(d * SR))


def off(k):
    """a factor near 1, further away the larger k is; exactly 1 in the first take"""
    return 1. if TAKE == 0 else float(np.clip(1 + k * J.normal(), 1 - 2.2 * k, 1 + 2.2 * k))


def filt(x, kind, f, order=2):
    return sosfilt(butter(order, np.array(f) / (SR / 2), kind, output='sos'), x)


def sweep(d, f0, f1, shape='sin', k=1.):
    if f0 != f1: q = off(.05); f0 *= q * off(.02); f1 *= q * off(.02); k *= off(.10)
    t = T(d) / d; f = f0 * (f1 / f0) ** (t ** k); p = 2 * np.pi * np.cumsum(f) / SR
    return {'sin': np.sin(p), 'saw': 2 * ((p / (2 * np.pi)) % 1) - 1, 'tri': 2 * np.abs(2 * ((p / (2 * np.pi)) % 1) - 1) - 1, 'sq': np.tanh(4 * np.sin(p))}[shape]


def env(n, a, d=None, p=2.):
    """attack seconds, exponential decay time constant (or none), short fade at the end"""
    t = np.arange(n) / SR; e = np.clip(t / max(a, 1e-4), 0, 1)
    if d: e = e * np.where(t > a, np.exp(-(t - a) / d), 1)
    f = min(n, int(.012 * SR)); e[-f:] *= np.linspace(1, 0, f); return e


def add(*parts):
    parts = [(o * off(.05), x * off(.13)) for o, x in parts]; n = max(int(o * SR) + len(x) for o, x in parts); y = np.zeros(n)
    for o, x in parts: i = int(o * SR); y[i:i + len(x)] += x
    return y


def E(x, a, d=None): return x * env(len(x), a, d and d * off(.12))


def room(x, mix=.25, d=.28, size=1.):
    n = int(d * SR * 2.2); ir = R.normal(0, 1, n) * np.exp(-np.arange(n) / (d * SR * .45)); ir = filt(ir, 'low', 5200); ir /= np.sqrt((ir ** 2).sum())
    L = len(x) + n; w = np.fft.irfft(np.fft.rfft(x, L) * np.fft.rfft(ir, L), L); y = np.zeros(L); y[:len(x)] = x; return y * (1 - mix * .4) + w * mix


def loop(x, fade=.25):
    """cross-fades the tail into the head so the sample repeats without a click"""
    f = int(fade * SR); w = np.linspace(0, 1, f); y = x[:-f].copy(); y[:f] = x[:f] * np.sqrt(w) + x[-f:] * np.sqrt(1 - w); return y


def clank(d=.18, f=(820, 1930, 3140, 4720), k=.05):
    q = off(.06); return sum(off(.18) * E(np.sin(2 * np.pi * p * q * off(.012) * T(d) * (1 + R.uniform(-.01, .01))), .001, k * (1 - i * .15)) / (i + 1) for i, p in enumerate(f)) + .7 * E(filt(noise(d), 'high', 2600), .0005, .012)


def servo(d=.32, a=240, b=520):
    q = off(.06); return .55 * E(filt(sweep(d, a, b, 'saw', .7), 'low', 2400), .03) * (1 + .25 * np.sin(2 * np.pi * 46 * q * T(d))) + .15 * E(filt(noise(d), 'band', (1200, 4200)), .03)


def wander(d, f=.35, k=.3):
    """slow drift around 1, so that a loop has no beat of its own"""
    x = R.normal(0, 1, int(d * 60) + 60); x = sosfilt(butter(2, min(.9, f / 30), output='sos'), x); x = x[30:] / (np.abs(x[30:]).max() + 1e-9)
    return 1 + k * np.interp(T(d), np.arange(len(x)) / 60, x)


def grains(d, n, lo, hi, when, short=.002, long=.010):
    """a swarm: thousands of tiny things touching metal. when(u) = how many there are at the moment u = 0..1"""
    y = np.zeros(int((d + .06) * SR)); u = np.linspace(0, 1, 400); w = np.cumsum(np.maximum(when(u), 0)); at = np.interp(R.random(n) * w[-1], w, u) * d
    for x in at:
        m = int(R.uniform(.006, .03) * SR); t = np.arange(m) / SR; f = lo * (hi / lo) ** R.random(); i = int(x * SR)
        y[i:i + m] += R.uniform(.15, 1) ** 2 * np.sin(2 * np.pi * f * t * (1 + R.uniform(-3, 3) * t)) * np.exp(-t / R.uniform(short, long)) * np.clip(t / .0004, 0, 1)
    return y / (np.abs(y).max() + 1e-9)


def flow(d, path, q=.16):
    """metal that runs like water: noise through resonances that move. path: centre frequencies over time, evenly spaced"""
    n = int(d * SR); x = R.normal(0, 1, n).tolist(); y = []; b = 512; l = h = 0.
    for c, i in zip(np.interp(np.arange(0, n, b) / n, np.linspace(0, 1, len(path)), path), range(0, n, b)):     # a filter whose frequency changes every few milliseconds
        g = float(2 * np.sin(np.pi * min(c, 9000) / (SR * 2)))
        for v in x[i:i + b]:
            l += g * h; h += g * (v - l - q * h); l += g * h; h += g * (v - l - q * h); y.append(h)
    y = np.array(y)
    return y / (np.abs(y).max() + 1e-9)


def build():
    """every sound once, as the current take"""
    global R
    S = {}
    S['pulsar_charge'] = E(.5 * sweep(1.45, 170, 1250, 'sin', .75) + .28 * sweep(1.45, 342, 2510, 'tri', .75) + .1 * filt(noise(1.45), 'band', (1800, 6000)), .5) * (1 + .18 * np.sin(2 * np.pi * np.cumsum(np.linspace(8, 34, len(T(1.45)))) / SR))
    S['pulsar_fire'] = room(add((0, 1.1 * E(sweep(.42, 1500, 74, 'sin', .32), .002, .12)), (0, .7 * E(filt(noise(.36), 'band', (500, 6500)), .001, .06)), (0, .8 * E(sweep(.38, 190, 42), .004, .12)), (.015, .35 * E(sweep(.3, 3300, 420, 'tri', .5), .001, .07))), .3, .3)
    S['pulsar_impact'] = room(add((0, E(filt(noise(.4), 'low', 2600), .001, .07)), (0, .9 * E(sweep(.4, 240, 38, 'sin', .5), .001, .12)), (.02, .22 * E(filt(noise(.35), 'high', 5200), .001, .1))), .3, .35)
    S['thruster_start'] = room(add((0, 1. * E(filt(noise(.95), 'band', (90, 1900)), .05, .34)), (0, .6 * E(sweep(.85, 62, 260, 'saw', .6), .06, .3)), (0, .7 * E(sweep(.3, 150, 46), .002, .11))), .2, .3)
    d = 13.4; t = T(d); S['thruster_loop'] = loop(.75 * filt(noise(d), 'band', (70, 900)) * (1 + .10 * np.sin(2 * np.pi * 11 * np.cumsum(wander(d, .5, .25)) / SR)) * wander(d, .7, .22) + .18 * filt(noise(d), 'band', (1500, 4800)) * wander(d, .5, .5) + .14 * np.sin(2 * np.pi * 88 * np.cumsum(wander(d, .3, .02)) / SR), 1.2)
    d = 9.7; S['thruster_air'] = loop(filt(noise(d), 'band', (900, 3600)) * wander(d, .8, .55) + .35 * filt(noise(d), 'high', 3800) * wander(d, 1.1, .7), 1.2)
    S['thruster_stop'] = add((0, .85 * E(filt(noise(.75), 'band', (80, 1300)), .01, .2)), (0, .5 * E(sweep(.7, 300, 48, 'tri', .6), .01, .22)))
    S['sonic_boom'] = room(add((0, 1.4 * E(filt(noise(1.1), 'low', 420), .002, .24)), (0, E(sweep(.9, 130, 26), .002, .28)), (.05, .7 * E(filt(noise(.8), 'low', 900), .002, .2)), (0, .35 * E(filt(noise(.3), 'high', 2500), .0005, .03))), .4, .7)
    S['corebeam_charge'] = E(.45 * sweep(1.85, 78, 640, 'saw', 1.3) * .6 + .5 * sweep(1.85, 156, 1980, 'sin', 1.2) + .2 * filt(noise(1.85), 'band', (900, 5000)) * np.linspace(0, 1, len(T(1.85))), 1.5) * (1 + .3 * np.sin(2 * np.pi * np.cumsum(np.linspace(5, 40, len(T(1.85)))) / SR))
    d = 2.25; t = T(d); S['corebeam_loop'] = loop(.5 * np.tanh(2.5 * np.sin(2 * np.pi * 96 * t + 1.6 * np.sin(2 * np.pi * 48 * t))) + .3 * np.sin(2 * np.pi * 768 * t + 2 * np.sin(2 * np.pi * 7 * t)) + .42 * filt(noise(d), 'band', (400, 5200)) * (1 + .2 * np.sin(2 * np.pi * 24 * t)))
    d = 1.75; t = T(d); S['laser_loop'] = loop(.32 * np.sin(2 * np.pi * 1480 * t + 1.2 * np.sin(2 * np.pi * 60 * t)) + .24 * np.tanh(3 * np.sin(2 * np.pi * 120 * t)) + .16 * filt(noise(d), 'high', 4200) + .1 * np.sin(2 * np.pi * 2960 * t))
    d = 7.3; S['flame_loop'] = loop(filt(noise(d), 'band', (110, 1500)) * (1 + .5 * filt(noise(d), 'low', 9) * 12) * wander(d, 1.2, .3) + .25 * filt(noise(d), 'high', 3400) * (R.random(int(d * SR)) > .92), .6)
    S['missile_launch'] = room(add(*[(i * .055, .8 * E(filt(noise(.6), 'band', (300, 5200)), .008, .13) + .4 * E(sweep(.6, 700, 1900, 'tri'), .01, .1)) for i in range(4)]), .25, .3)
    S['faceplate'] = add((0, servo(.2, 420, 980)), (.17, 1.1 * clank(.2)), (.19, .6 * clank(.14, (1240, 2720, 4100))))
    S['equip'] = room(add((0, .9 * clank(.2, (520, 1330, 2510))), (.07, servo(.24, 300, 700)), (.27, 1.2 * clank(.25)), (.34, .5 * E(filt(noise(.2), 'high', 5000), .002, .05))), .2, .2)

    S['recall'] = room(add((0, .6 * E(sweep(.16, 880, 1320), .004, .09)), (.13, .7 * E(sweep(.3, 1320, 1760), .004, .13)), (.13, .3 * E(sweep(.4, 2640, 3520, 'tri'), .004, .1)), (.3, .3 * E(filt(noise(.6), 'band', (500, 3000)), .15, .16))), .35, .4)
    S['power_up'] = room(add((0, .65 * E(sweep(1.15, 58, 440, 'saw', .7) * .5 + sweep(1.15, 116, 880, 'sin', .7), .5, .3)), (.82, .5 * E(np.sin(2 * np.pi * 1320 * T(.35)), .003, .12)), (.92, .45 * E(np.sin(2 * np.pi * 1760 * T(.4)), .003, .15))), .25, .4)
    S['power_down'] = room(add((0, .8 * E(sweep(1.35, 720, 36, 'saw', .6) * .45 + sweep(1.35, 360, 30, 'sin', .6), .01, .5)), (0, .35 * E(filt(noise(.9), 'low', 700), .02, .3))), .25, .4)
    S['alarm'] = add((0, .5 * E(sweep(.17, 980, 980, 'sq'), .004)), (.24, .5 * E(sweep(.17, 740, 740, 'sq'), .004)))
    S['alarm'] = filt(S['alarm'], 'low', 3600)
    S['lock_on'] = add((0, .5 * E(sweep(.06, 1900, 1900), .002, .04)), (.08, .5 * E(sweep(.06, 1900, 1900), .002, .04)), (.16, .65 * E(sweep(.16, 2540, 2540), .002, .08)))
    S['heavy_step'] = room(add((0, 1.2 * E(sweep(.3, 110, 34), .001, .08)), (0, .6 * E(filt(noise(.24), 'low', 900), .001, .045)), (.02, .45 * clank(.24, (260, 610, 1180), .06)), (.1, .3 * servo(.22, 130, 220))), .2, .25)
    S['slam'] = room(add((0, 1.6 * E(sweep(1.0, 120, 22), .001, .26)), (0, 1.2 * E(filt(noise(1.0), 'low', 1300), .001, .16)), (.05, .6 * clank(.5, (180, 430, 760), .14)), (.12, .6 * E(filt(noise(1.1), 'low', 2400), .06, .28))), .4, .7)
    S['shield'] = room(add((0, .6 * E(sweep(.6, 420, 640, 'tri'), .006, .2)), (0, .4 * E(np.sin(2 * np.pi * 1270 * T(.6)) * np.sin(2 * np.pi * 33 * T(.6)), .004, .16)), (0, .3 * E(filt(noise(.3), 'high', 3400), .001, .05))), .35, .35)
    S['gantry_servo'] = add((0, servo(.55, 150, 330)), (.5, servo(.3, 330, 200)), (.76, .5 * clank(.16, (420, 1010, 1850))))
    z = filt(noise(.5), 'band', (1700, 8200)) * (R.random(int(.5 * SR)) > .35) * (.5 + .5 * np.sign(np.sin(2 * np.pi * 100 * T(.5)))); S['gantry_weld'] = add((0, .8 * E(z, .004, .22)), (0, .3 * E(np.tanh(4 * np.sin(2 * np.pi * 100 * T(.5))), .004, .2)))
    S['gantry_stage'] = room(add((0, 1. * clank(.3, (310, 760, 1420, 2300), .09)), (.05, .6 * E(filt(noise(.5), 'band', (700, 5200)), .01, .13)), (.18, .45 * E(np.sin(2 * np.pi * 880 * T(.3)), .004, .11)), (.28, .45 * E(np.sin(2 * np.pi * 1174.7 * T(.4)), .004, .14))), .3, .4)
    S['gantry_complete'] = room(add(*[(i * .11, .5 * E(np.sin(2 * np.pi * f * T(.8)) + .3 * np.sin(4 * np.pi * f * T(.8)), .006, .26)) for i, f in enumerate((587.3, 740, 880, 1174.7))], (0, .7 * clank(.35, (240, 590, 1100), .1)), (.33, .35 * E(sweep(1.0, 120, 480), .3, .3))), .35, .5)
    d = 14.; t = T(d); S['reactor_hum'] = loop(.55 * (np.sin(2 * np.pi * 60 * t) * wander(d, .25, .25) + .6 * np.sin(2 * np.pi * 120 * t + .5) * wander(d, .3, .4) + .22 * np.sin(2 * np.pi * 240.3 * t) * wander(d, .4, .6)) + .05 * np.sin(2 * np.pi * 963 * t + np.sin(2 * np.pi * .31 * t)) * wander(d, .3, .9) + .12 * filt(noise(d), 'band', (180, 900)) * wander(d, .4, .6), 2.0)
    S['ui_click'] = add((0, .5 * E(sweep(.05, 2400, 1700, 'tri'), .001, .014)), (.022, .35 * E(sweep(.05, 3100, 2600), .001, .012)))
    S['hud_boot'] = room(add(*[(i * .07, .35 * E(sweep(.05, 1500 + 260 * i, 1500 + 260 * i), .002, .03)) for i in range(5)], (.36, .5 * E(np.sin(2 * np.pi * 1760 * T(.4)) + .5 * np.sin(2 * np.pi * 2637 * T(.4)), .004, .13)), (0, .25 * E(sweep(.7, 90, 520, 'saw', .8), .3, .15))), .25, .3)

    # ---- machines that put suits on. A separate generator, so the older sounds stay exactly as they were
    R = np.random.default_rng((616, TAKE))

    def hydraulic(d, a=62, b=96): t = T(d); return .7 * E(filt(sweep(d, a, b, 'saw', .8), 'low', 640), .05) * (1 + .3 * np.sin(2 * np.pi * 23 * t)) + .4 * E(filt(noise(d), 'band', (300, 2100)), .06) + .15 * E(filt(noise(d), 'high', 3800), .08)

    def tick(f=2300): return E(np.sin(2 * np.pi * f * T(.03)), .0005, .006) + .8 * E(filt(noise(.03), 'high', 2200), .0004, .005)

    S['rig_hydraulic'] = room(add((0, hydraulic(.8)), (.72, .7 * clank(.22, (240, 560, 1010, 1720), .07)), (.75, .5 * E(filt(noise(.3), 'high', 3000), .004, .09))), .2, .25)
    S['rig_ratchet'] = room(add(*[(i * .062, (.6 + .08 * i) * tick(1500 + 90 * i) + .25 * E(sweep(.03, 210, 130), .001, .012)) for i in range(9)], (.58, .8 * clank(.2, (360, 870, 1610), .06))), .2, .22)
    S['rig_clamp'] = room(add((0, 1.2 * E(sweep(.22, 170, 52), .001, .06)), (0, 1. * clank(.3, (290, 700, 1330, 2210), .08)), (.05, .4 * clank(.2, (980, 2140, 3300), .04))), .25, .3)
    S['rig_hammer'] = room(add((0, 1.1 * clank(.55, (612, 1480, 2390, 3730, 5210), .2)), (0, .9 * E(sweep(.12, 260, 90), .0006, .03)), (.13, .28 * clank(.3, (640, 1540, 2510), .09))), .3, .4)
    S['rig_wrench'] = room(add(*[(i * .085 + R.uniform(0, .01), add((0, .7 * tick(1900)), (0, .5 * E(filt(noise(.05), 'band', (700, 3200)), .001, .016)))) for i in range(6)], (0, .3 * servo(.5, 120, 210)), (.53, .7 * clank(.16, (520, 1240, 2280), .04))), .15, .2)
    S['rig_steam'] = room(add((0, 1. * E(filt(noise(1.1), 'high', 2100), .02, .3)), (0, .5 * E(filt(noise(1.1), 'band', (500, 2400)), .01, .2)), (0, .5 * E(sweep(.1, 190, 70), .001, .03))), .3, .35)
    t = T(.62); S['rig_drill'] = room(add((0, .5 * E(np.tanh(3 * np.sin(2 * np.pi * np.cumsum(180 + 240 * np.clip(t / .12, 0, 1)) / SR)) * (1 + .3 * np.sin(2 * np.pi * 31 * t)), .02) + .25 * E(filt(noise(.62), 'band', (2200, 7000)), .03)), (.55, .5 * clank(.12, (760, 1810, 2930), .03))), .12, .15)
    S['rig_latch'] = room(add((0, .9 * clank(.12, (1240, 2610, 4080), .025)), (.055, 1. * clank(.18, (690, 1570, 2760), .05)), (0, .5 * E(sweep(.08, 230, 120), .001, .02))), .15, .18)
    S['rig_whir'] = room(add((0, servo(.42, 380, 860)), (.32, .5 * servo(.26, 860, 520)), (0, .18 * E(sweep(.6, 1400, 2300, 'tri'), .1, .3))), .15, .2)
    S['rig_unfold'] = room(add(*[(R.uniform(0, .62), R.uniform(.25, .7) * clank(.09, tuple(np.array((900, 2050, 3400)) * R.uniform(.7, 1.5)), .02)) for _ in range(17)], (0, .6 * servo(.4, 260, 640)), (.34, .55 * servo(.36, 520, 300)), (.68, .9 * clank(.2, (430, 1090, 1980), .06))), .2, .22)
    S['suit_boot_old'] = room(add((0, .8 * E(filt(sweep(.5, 34, 58, 'saw'), 'low', 420), .05, .2)), (.12, .5 * E(z[:int(.35 * SR)] if len(z) > int(.35 * SR) else z, .004, .1)), (.42, .6 * E(filt(sweep(.6, 42, 74, 'saw'), 'low', 520), .05, .25)), (.95, 1.1 * E(filt(sweep(1.5, 46, 112, 'saw', .6), 'low', 900), .25, .7)), (.95, .4 * E(filt(noise(1.4), 'low', 700), .3, .5)), (1.0, .6 * clank(.4, (210, 480, 930), .12))), .3, .45)
    S['suit_boot'] = room(add((0, .8 * E(sweep(1.5, 52, 208, 'saw', .5) * .4 + sweep(1.5, 104, 416, 'sin', .5), .18, .6)), (.30, .55 * E(sweep(1.0, 520, 1040, 'sin', .5) + .4 * sweep(1.0, 780, 1560, 'sin', .5), .12, .35)), (0, .9 * E(sweep(.3, 140, 48), .002, .09)), *[(.62 + i * .07, .3 * E(np.sin(2 * np.pi * q * T(.4)), .004, .13)) for i, q in enumerate((1046, 1318, 1568, 2093))]), .35, .45)
    S['case_latch'] = room(add((0, 1. * clank(.1, (1520, 3010, 4700), .02)), (.03, .8 * clank(.16, (820, 1930, 3260), .04)), (.02, .6 * E(sweep(.07, 300, 160), .0008, .016))), .15, .15)
    S['case_set'] = room(add((0, 1. * E(sweep(.16, 150, 60), .001, .04)), (0, .6 * clank(.2, (410, 980, 1720), .05)), (.05, .25 * E(filt(noise(.12), 'band', (600, 2600)), .002, .03))), .15, .2)
    # ---- deliveries from orbit
    S['orbital_request'] = room(add(*[(i * .13, .5 * E(np.sin(2 * np.pi * q * T(.12)), .003, .05)) for i, q in enumerate((1174.7, 1174.7, 1568, 2349))], (.6, .35 * E(sweep(.9, 2349, 2349) * (1 + .5 * np.sin(2 * np.pi * 17 * T(.9))), .01, .3)), (0, .3 * E(filt(noise(1.4), 'band', (1800, 4200)), .1, .5))), .35, .4)
    S['orbital_track'] = add((0, .5 * E(np.sin(2 * np.pi * 1760 * T(.07)), .002, .03)), (.1, .4 * E(np.sin(2 * np.pi * 2217 * T(.08)), .002, .03)))
    d = 7.; t = T(d); u = t / d; S['orbital_entry'] = room(np.clip(u * 1.5, .05, 1) ** 1.6 * (1.1 * filt(noise(d), 'band', (30, 320)) * 2.2 + .35 * filt(noise(d), 'band', (300, 1500)) * (1 + .5 * filt(noise(d), 'low', 8) * 10) + .25 * sweep(d, 460, 120, 'tri', 1.4) * u) * np.clip((1 - u) * 6, 0, 1), .3, .6)
    d = 6.8; t = T(d); S['retro_burn'] = room(add((0, 1.3 * E(filt(noise(1.2), 'low', 380), .003, .3)), (0, E(filt(noise(d), 'band', (55, 1100)) * (1 + .18 * np.sin(2 * np.pi * 13 * t)) + .3 * filt(noise(d), 'band', (1500, 5200)) + .3 * np.sin(2 * np.pi * 54 * t), .12) * np.interp(t, (0, .6, 4.6, 5.9, 6.8), (.4, .7, 1, 1.1, 0)))), .3, .5)
    S['pod_impact'] = room(add((0, 1.8 * E(sweep(1.4, 105, 19), .001, .36)), (0, 1.4 * E(filt(noise(1.4), 'low', 1000), .001, .2)), (.02, .9 * clank(.9, (120, 290, 540, 910), .26)), (.1, .8 * E(filt(noise(2.0), 'low', 1900), .1, .5)), (.35, .35 * E(filt(noise(1.6), 'high', 2600), .2, .4))), .45, .8)
    S['pod_open'] = room(add((0, 1. * E(filt(noise(.9), 'high', 1900), .01, .22)), (.05, .9 * hydraulic(1.35, 48, 84)), (.1, .8 * clank(.4, (180, 430, 820), .12)), (1.3, 1.1 * clank(.5, (150, 370, 690, 1240), .14))), .3, .4)
    S['pod_launch'] = room(add((0, 1.2 * E(filt(noise(3.4), 'band', (45, 1300)), .15, 1.3)), (0, .9 * E(sweep(.6, 120, 40), .002, .2)), (.1, .4 * E(sweep(3.0, 60, 190, 'saw', .7), .4, 1.1))), .35, .6)
    # ---- space
    d = 5.; t = T(d); S['trans_lunar'] = room(add((0, E(sweep(d, 40, 210, 'saw', 1.5) * .35 + sweep(d, 80, 640, 'sin', 1.7) * .5 + filt(noise(d), 'band', (120, 2600)) * np.linspace(.1, 1, len(t)) ** 2, 2.2, 1.2)), (2.3, 1.2 * E(sweep(1.6, 150, 24), .002, .45))), .4, .8)
    d = 37.; t = T(d); S['cosmos_drone'] = loop(.4 * np.sin(2 * np.pi * 41 * t) * wander(d, .10, .5) + .28 * np.sin(2 * np.pi * 61.7 * t + 1.5 * np.sin(2 * np.pi * t / 11.3)) * wander(d, .08, .8) + .16 * np.sin(2 * np.pi * 92.3 * t) * np.clip(wander(d, .07, 1.) - .6, 0, 1.4) + .10 * np.sin(2 * np.pi * 184.9 * t + .7 * np.sin(2 * np.pi * t / 7.1)) * np.clip(wander(d, .09, 1.) - .9, 0, 1) + .35 * filt(noise(d), 'low', 140) * wander(d, .12, .5), 4.0)
    S['moon_step'] = add((0, .9 * E(filt(noise(.22), 'low', 720), .006, .05)), (.02, .35 * E(filt(noise(.16), 'band', (700, 2100)), .008, .035)))

    # ---- JIM: a soft chime, and speech without words for computers that have no voice
    S['jim_chime'] = room(add((0, .5 * E(np.sin(2 * np.pi * 880 * T(.5)) + .35 * np.sin(2 * np.pi * 1760 * T(.5)), .004, .12)), (.09, .5 * E(np.sin(2 * np.pi * 1318.5 * T(.7)) + .3 * np.sin(2 * np.pi * 2637 * T(.7)), .004, .18)), (0, .12 * E(sweep(.35, 300, 900, 'tri'), .05, .12))), .3, .35)
    def syllable(d, f0, f1, a, b):
        t = T(d); p = 2 * np.pi * np.cumsum(np.linspace(f0, f1, len(t))) / SR; x = 2 * ((p / (2 * np.pi)) % 1) - 1
        return E(filt(x, 'band', (a * .88, a * 1.12)) * 1.6 + filt(x, 'band', (b * .92, b * 1.08)) + .25 * filt(x, 'low', 300), .018, d * .7)
    S['jim_talk'] = room(add(*[(o, syllable(d, f0, f1, a, b)) for o, d, f0, f1, a, b in ((0, .13, 118, 124, 520, 1500), (.14, .11, 126, 120, 380, 2100), (.27, .19, 121, 108, 640, 1200), (.52, .12, 112, 118, 450, 1800), (.65, .12, 119, 114, 560, 1100), (.78, .26, 112, 92, 420, 1650))]), .25, .3)

    # ---- the lunar shuttle: a deep turbine for a machine of forty tons
    d = 14.6; t = T(d); S['ship_engine'] = loop(.5 * np.tanh(1.8 * np.sin(2 * np.pi * 48 * t + 1.1 * np.sin(2 * np.pi * 24 * t))) * wander(d, .4, .2) + .22 * np.sin(2 * np.pi * 96 * t + .8 * np.sin(2 * np.pi * .37 * t)) * wander(d, .3, .5) + .5 * filt(noise(d), 'band', (60, 620)) * wander(d, .9, .25) + .06 * np.sin(2 * np.pi * 740 * t + 2.2 * np.sin(2 * np.pi * .23 * t)) * wander(d, .25, .8) + .12 * filt(noise(d), 'band', (1800, 4200)) * wander(d, .6, .6), 1.6)
    S['ship_ignite'] = room(add((0, .8 * E(filt(noise(2.2), 'band', (70, 900)), .35, .7)), (0, .5 * E(sweep(2.2, 38, 150, 'saw', .7) * .6, .5, .6)), (.05, .3 * E(sweep(1.9, 300, 1500), .7, .4)), (.62, .5 * E(filt(noise(1.2), 'low', 260), .01, .5))), .2, .5)
    S['ship_boost'] = room(add((0, 1.0 * E(filt(noise(2.4), 'band', (50, 760)), .015, .9)), (0, .9 * E(sweep(.8, 120, 34), .004, .3)), (.02, .35 * E(sweep(1.6, 520, 1900, 'saw', .6) * .5, .05, .5)), (.1, .3 * E(filt(noise(2.), 'high', 2600), .1, .6))), .25, .6)
    S['ship_warp'] = room(add((0, .5 * E(sweep(1.7, 90, 1250), 1.45, .12)), (0, .4 * E(filt(noise(1.7), 'band', (300, 3000)), 1.5, .12)), (1.62, 1.2 * E(sweep(1.5, 150, 28), .003, .5)), (1.62, .9 * E(filt(noise(1.8), 'band', (40, 1400)), .003, .6)), (1.66, .25 * E(sweep(2.0, 1900, 240), .02, .7))), .35, .8)
    S['ship_hatch'] = room(add((0, .8 * hydraulic(1.0, 70, 128)), (0, .35 * E(filt(noise(.5), 'high', 1700), .01, .16)), (.92, .55 * clank(.2, (420, 930, 1480), .06))), .2, .35)
    S['ship_land'] = room(add((0, 1.1 * E(sweep(.5, 96, 34), .003, .16)), (.01, .6 * clank(.3, (260, 610, 990, 1510), .09)), (.05, .6 * E(filt(noise(1.1), 'band', (900, 5200)), .04, .3)), (.12, .4 * hydraulic(.6, 110, 58))), .2, .4)

    # ---- the cave: hammer, anvil, bellows. Again a generator of its own
    R = np.random.default_rng((1963, TAKE))
    def anvil(d, f, k, hit=1.): return add((0, clank(d, f, k)), (0, .8 * hit * E(sweep(.09, 330, 95), .0005, .022)), (0, .55 * hit * E(filt(noise(.05), 'band', (1500, 7000)), .0003, .007)))
    S['forge_strike'] = room(add((0, 1. * anvil(.7, (742, 1655, 2870, 4110, 6020), .16)), (.14, .16 * clank(.25, (790, 1720), .05))), .28, .4)
    S['forge_ring'] = room(add((0, 1. * anvil(1.5, (1046, 2093, 3310, 4970, 7030), .42)), (0, .35 * E(np.sin(2 * np.pi * 1568 * T(1.3)), .001, .4)), (.16, .22 * clank(.4, (1090, 2180, 3400), .1))), .32, .55)
    S['forge_dull'] = room(add((0, .8 * clank(.16, (310, 520, 890), .028)), (0, .9 * E(sweep(.1, 190, 70), .0008, .03)), (0, .4 * E(filt(noise(.06), 'low', 1400), .0005, .014))), .15, .2)
    S['forge_load'] = room(add(*[(R.uniform(0, .34) + (.02 if i else 0), R.uniform(.35, .9) * clank(.16, tuple(np.array((620, 1480, 2760)) * R.uniform(.6, 1.6)), .03)) for i in range(11)], (0, .5 * E(filt(noise(.4), 'band', (400, 2600)), .01, .1))), .2, .3)
    t = T(.95); S['forge_bellows'] = room(add((0, 1.1 * filt(noise(.95), 'band', (120, 1500)) * np.sin(np.pi * np.clip(t / .8, 0, 1)) ** 1.4), (.12, .5 * filt(noise(.7), 'low', 260) * np.sin(np.pi * np.linspace(0, 1, len(T(.7))))), (.1, .22 * E(filt((R.random(int(.6 * SR)) > .9985) * 1., 'band', (900, 5200)) * 9, .01)), (0, .12 * servo(.3, 90, 70))), .2, .3)
    S['forge_quench'] = room(add((0, 1. * E(filt(noise(1.7), 'high', 1700), .015, .42)), (.05, .5 * E(filt(noise(1.4), 'band', (300, 1500)) * (1 + .6 * np.sin(2 * np.pi * 17 * T(1.4))), .03, .35)), (0, .4 * clank(.3, (880, 1900, 3100), .05))), .25, .35)
    S['forge_triumph'] = room(add(*[(x, g * anvil(1.2, (523, 1046, 1568, 3136), .34)) for x, g in ((0, .9), (.42, .9), (.84, 1.), (1.05, .8), (1.26, 1.1))], *[(x, 1. * E(np.tanh(2.2 * (sweep(1.5, f, f, 'saw') + .7 * sweep(1.5, f * 1.5, f * 1.5, 'saw') + .6 * sweep(1.5, f * 2, f * 2, 'saw'))) * .42, .012, .5)) for x, f in ((0, 73.4), (.42, 73.4), (.84, 87.3), (1.26, 98.))], (1.26, 1.2 * E(sweep(1.3, 98, 40), .002, .35))), .35, .6)

    # ---- nanotech: a swarm that pours out of its housing, runs over the body and turns into armour
    R = np.random.default_rng((50, TAKE))
    bell = lambda c, w: lambda u: np.exp(-((u - c) / w) ** 2)
    hum = lambda d, f, k=1.: sum(np.sin(2 * np.pi * f * q * T(d) * (1 + .004 * i) + i) / (1 + i) for i, q in enumerate((1, 2.01, 2.98, 4.07))) * k
    d = 2.45; q = off(.08); S['nano_flow'] = room(add(
        (0, .9 * E(sweep(.16, 210 * q, 60), .002, .05)), (.02, .45 * E(filt(noise(.2), 'high', 3000), .002, .03)),                                  # the housing opens
        (.03, .62 * grains(2.2, 1500, 1500 * q, 7800 * q, lambda u: .10 + bell(.30, .22)(u) + .8 * bell(.72, .16)(u))),                                # the swarm
        (.05, .42 * E(flow(2.1, [380 * q, 900 * q, 700 * q, 1500 * q, 1150 * q, 2300 * q]) * wander(2.1, 5, .5), .22)), (.10, .26 * E(flow(1.9, [1500, 2600, 2100, 3900, 3000, 5200], .10) * wander(1.9, 7, .6), .3)),
        (.05, .34 * E(sweep(2.2, 46 * q, 96 * q, 'sin', .8) * wander(2.2, 3, .2), .5)), (.2, .10 * E(hum(1.9, 520 * q) * np.linspace(.2, 1, len(T(1.9))), .8)),
        (2.02, .7 * E(sweep(.2, 170, 58), .001, .05)), (2.02, .55 * clank(.16, (980, 2210, 3600), .03)), (2.10, .35 * clank(.12, (1500, 3300, 5100), .02)), (2.05, .22 * E(np.sin(2 * np.pi * 740 * T(.5)) + .5 * np.sin(2 * np.pi * 1108 * T(.5)), .01, .16))), .26, .35)
    d = 1.75; q = off(.08); S['nano_retract'] = room(add(
        (0, .5 * clank(.10, (1350, 2900, 4400), .02)), (.02, .60 * grains(1.5, 1000, 1200 * q, 6800 * q, lambda u: .15 + bell(.22, .2)(u) + .5 * bell(.75, .18)(u))),
        (.02, .45 * E(flow(1.5, [2400 * q, 1500 * q, 1800 * q, 900 * q, 420 * q]) * wander(1.5, 5, .5), .08)), (0, .32 * E(sweep(1.5, 104 * q, 44 * q), .15)),
        (1.42, .8 * E(sweep(.18, 90, 240, 'sin', .6), .02, .06)), (1.55, .65 * E(sweep(.14, 220, 66), .001, .04)), (1.56, .4 * clank(.12, (1150, 2600, 4100), .025))), .24, .3)
    q = off(.12); S['nano_form'] = room(add((0, .7 * grains(.55, 420, 1700 * q, 8200 * q, lambda u: bell(.35, .3)(u))), (0, .45 * E(flow(.6, [700 * q, 1900 * q, 1400 * q]), .08, .25)), (0, .35 * E(sweep(.5, 70, 130), .06, .2)), (.46, .5 * clank(.12, (1250, 2700, 4300), .022))), .2, .25)
    q = off(.10); S['nano_spray'] = room(add((0, .55 * grains(.8, 300, 2200 * q, 8600 * q, lambda u: bell(.5, .4)(u))), (0, .5 * E(flow(.85, [1900 * q, 2700 * q, 2100 * q]) * np.sin(np.pi * T(.85) / .85), .1))), .2, .25)

    # ---- the great arms: heavy gear motors, brakes, screwdrivers
    R = np.random.default_rng((300, TAKE))
    def motor(d, a, b, c, grit=.3):
        """speeds up to b, brakes to c; you hear the teeth of the gears"""
        t = T(d); f = np.interp(t / d, (0, .22, .72, 1), (a, b, b, c)) * off(.07) * wander(d, 4, .02); p = 2 * np.pi * np.cumsum(f) / SR
        return E((.5 * np.tanh(1.6 * np.sin(p)) + .28 * np.sin(2.01 * p) + .22 * np.sin(5.03 * p + .6 * np.sin(p)) + .10 * np.sin(11.1 * p)) * (1 + .22 * np.sin(p / 7)) + grit * filt(noise(d), 'band', (500, 3800)) * (.4 + .6 * f / f.max()), .05) * np.interp(t / d, (0, .1, .85, 1), (.3, 1, .8, .0))
    S['arm_swing'] = room(add((0, .30 * clank(.10, (520, 1180, 2050), .03)), (.03, motor(1.05, 48, 172, 60)), (1.02, .75 * E(sweep(.14, 120, 52), .001, .045)), (1.02, .45 * clank(.2, (330, 760, 1390), .05)), (1.05, .25 * E(filt(noise(.3), 'high', 2800), .004, .07))), .24, .35)
    S['arm_reach'] = room(add((0, motor(.62, 90, 250, 120, .22)), (.60, .5 * clank(.14, (460, 1090, 1980), .035))), .2, .28)
    S['ring_spin'] = room(add((0, motor(1.7, 60, 330, 90, .25)), *[(.10 + 1.45 * (i / 15) ** .92, .34 * tick(1700 + 60 * (i % 4))) for i in range(16)], (0, .3 * E(sweep(1.6, 130, 260, 'tri'), .4, .8)), (1.62, .6 * clank(.18, (610, 1420, 2500), .04))), .2, .28)
    def bolt(o, f=1.): t = T(.19); return [(o, .55 * E(np.tanh(3 * np.sin(2 * np.pi * np.cumsum(np.interp(t, (0, .04, .14, .19), (150, 520, 470, 180)) * f) / SR)) + .5 * filt(noise(.19), 'band', (2400, 7600)), .006)), (o + .17, .8 * tick(2100 * f)), (o + .175, .55 * E(sweep(.05, 260, 110), .0006, .014))]
    S['bolt_gun'] = room(add(*bolt(0, off(.10)), *bolt(.30, off(.10)), *bolt(.52, off(.10))), .16, .2)
    S['plate_shut'] = room(add((0, .28 * servo(.28, 420, 760)), *[(.05 + i * .055 + R.uniform(0, .018), (.35 + .13 * i) * clank(.12, tuple(np.array((980, 2240, 3700)) * (1.25 - .09 * i)), .026)) for i in range(5)], (.36, 1. * E(sweep(.16, 200, 62), .0008, .05)), (.36, .9 * clank(.26, (420, 1010, 1830, 2900), .06)), (.40, .28 * E(filt(noise(.35), 'high', 3200), .004, .09))), .2, .26)
    S['frame_dock'] = room(add((0, .5 * hydraulic(.5, 58, 88)), (.40, 1.1 * E(sweep(.28, 150, 44), .001, .08)), (.40, 1. * clank(.4, (240, 590, 1070, 1830), .10)), (.52, .5 * tick(1500)), (.58, .5 * tick(1700)), (.64, .6 * tick(1900)), (.55, .3 * E(filt(noise(.4), 'high', 2600), .01, .12))), .26, .36)
    S['floor_open'] = room(add((0, .8 * hydraulic(.95, 44, 70)), (0, .6 * clank(.2, (260, 610, 1130), .06)), (.90, 1. * E(sweep(.24, 130, 40), .001, .08)), (.90, .7 * clank(.32, (210, 520, 930), .09))), .26, .38)
    # ---- guns of the starfighter
    R = np.random.default_rng((2026, TAKE))
    S['ship_cannon'] = room(add((0, 1.0 * E(np.tanh(2.6 * sweep(.34, 1180, 120, 'tri', .42)), .0008, .085)), (0, .8 * E(sweep(.30, 260, 46, 'sin', .5), .0008, .075)), (0, .55 * E(filt(noise(.12), 'band', (900, 7000)), .0004, .018)), (.012, .35 * E(sweep(.42, 2450, 310, 'sin', .5) * (1 + .5 * np.sin(2 * np.pi * 41 * T(.42))), .002, .11)), (.05, .3 * E(filt(noise(.5), 'band', (160, 1200)), .01, .16))), .26, .42)
    # ---- quest book: three bells going up, and a handful of coins
    R = np.random.default_rng((2027, TAKE))
    def bell(f, d, k): t = T(d); return E(np.sin(2 * np.pi * f * t) + .34 * np.sin(2 * np.pi * 2.005 * f * t) + .16 * np.sin(2 * np.pi * 3.01 * f * t) * np.exp(-t * 9) + .10 * np.sin(2 * np.pi * 5.4 * f * t) * np.exp(-t * 26), .003, k)
    last = (1174.7, 1318.5, 1480.)[TAKE % 3]
    S['quest_done'] = room(add((0, .42 * bell(587.3, .9, .22)), (.085, .42 * bell(880., 1., .26)), (.17, .52 * bell(last, 1.5, .42)), (.17, .16 * bell(last / 2, 1.5, .5)), (0, .05 * E(filt(noise(.5), 'high', 5200), .12, .2))), .28, .5)
    S['quest_claim'] = room(add(*[(i * .042 + R.uniform(0, .012), (.42 - .03 * i) * bell(f * off(.05), .5, .075)) for i, f in enumerate((1760, 2093, 1975, 2637, 2349, 3136))], (0, .22 * E(sweep(.22, 380, 760, 'tri'), .01, .07))), .2, .3)
    multiverse_sounds.extra(S, globals())
    workshop_sounds.extra(S, globals())
    liquid_sounds.extra(S, globals())
    return S


LOUD = dict(quest_done=.6, quest_claim=.5, reactor_hum=.5, ui_click=.5, thruster_loop=.62, thruster_air=.5, flame_loop=.62, laser_loop=.5, corebeam_loop=.7, gantry_weld=.6, gantry_servo=.6, lock_on=.55, alarm=.55, heavy_step=.8, hud_boot=.5, rig_drill=.55, rig_whir=.6, rig_steam=.6, orbital_track=.45, cosmos_drone=.4, moon_step=.6, jim_chime=.45, jim_talk=.5, ship_engine=.6, ship_hatch=.7,
            nano_flow=.78, nano_retract=.72, nano_form=.6, nano_spray=.45, arm_swing=.7, arm_reach=.55, ring_spin=.6, bolt_gun=.5, plate_shut=.8, frame_dock=.85, floor_open=.8)
SILENT = {'ui_click', 'hud_boot', 'lock_on', 'orbital_track', 'cosmos_drone', 'jim_chime', 'thruster_air'}                        # no subtitle
ONCE = {'ui_click', 'hud_boot', 'lock_on', 'alarm', 'orbital_request', 'orbital_track', 'orbital_entry', 'retro_burn', 'pod_launch', 'pod_impact', 'trans_lunar', 'jim_chime', 'gantry_complete', 'forge_triumph', 'recall', 'suit_boot_old', 'ship_warp',
        'thruster_loop', 'thruster_air', 'corebeam_loop', 'laser_loop', 'flame_loop', 'reactor_hum', 'cosmos_drone', 'ship_engine'}     # signals, melodies, loops
OFTEN = {'pulsar_fire', 'ship_cannon', 'pulsar_impact', 'heavy_step', 'moon_step', 'equip', 'faceplate', 'rig_latch', 'rig_clamp', 'rig_unfold', 'rig_whir', 'rig_hydraulic', 'rig_hammer', 'gantry_weld', 'gantry_servo', 'forge_strike', 'forge_dull', 'forge_bellows', 'forge_load',
         'thruster_start', 'thruster_stop', 'nano_form', 'nano_spray', 'arm_swing', 'arm_reach', 'plate_shut', 'bolt_gun'}


ONCE |= multiverse_sounds.ONCE | workshop_sounds.ONCE; OFTEN |= multiverse_sounds.OFTEN | workshop_sounds.OFTEN | liquid_sounds.OFTEN; LOUD = {**LOUD, **multiverse_sounds.LOUD, **workshop_sounds.LOUD, **liquid_sounds.LOUD}


def takes(k): return 1 if k in ONCE else 5 if k in OFTEN else 3


def cook(take):
    """all sounds of one take, written to files; returns their lengths"""
    global TAKE, R, J
    TAKE = take; R = np.random.default_rng((1963, take)); J = np.random.default_rng((7, take)); out = {}
    for k, x in build().items():
        if take >= takes(k): continue
        x = filt(np.asarray(x), 'high', 24); x = np.tanh(x / np.abs(x).max() * 1.25); x = x / np.abs(x).max() * LOUD.get(k, .85); f = f'{ROOT}/sounds/{k}{take + 1 if takes(k) > 1 else ""}.ogg'
        assert np.isfinite(x).all(), k
        with sf.SoundFile(f, 'w', SR, 1, format='OGG', subtype='VORBIS') as o:
            for i in range(0, len(x), 4096): o.write(x[i:i + 4096])
        y, sr = sf.read(f); assert y.ndim == 1 and sr == SR and abs(len(y) - len(x)) < 4000 and np.abs(y).max() > .2, (k, y.shape, np.abs(y).max())
        out[k] = len(x) / SR
    return out


if __name__ == '__main__':
    from multiprocessing import Pool
    os.makedirs(f'{ROOT}/sounds', exist_ok=True)
    for f in os.listdir(f'{ROOT}/sounds'): os.remove(f'{ROOT}/sounds/{f}')
    with Pool(5) as pool: made = pool.map(cook, range(5))
    js = {}
    for k in made[0]:
        far = k in ('ship_ignite', 'ship_land', 'sonic_boom', 'slam', 'gantry_complete', 'missile_launch', 'corebeam_charge') or k in multiverse_sounds.FAR | workshop_sounds.FAR
        huge = k in ('orbital_entry', 'retro_burn', 'pod_impact', 'pod_launch', 'ship_boost', 'ship_warp') or k in multiverse_sounds.HUGE | workshop_sounds.HUGE
        js[k] = {'sounds': [{'name': f'orbitwright:{k}{i + 1 if takes(k) > 1 else ""}', **({'attenuation_distance': 160 if huge else 40} if far or huge else {})} for i in range(takes(k))]}
        if k not in SILENT: js[k]['subtitle'] = f'subtitles.orbitwright.{k}'
    json.dump(js, open(f'{ROOT}/sounds.json', 'w'), indent=1)
    print(len(js), 'sounds in', sum(takes(k) for k in js), 'takes', {k: round(v, 2) for k, v in made[0].items()})
