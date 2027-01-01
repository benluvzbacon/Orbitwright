"""Sounds of other Earths, storms, ice and the big machines. They get a generator of their own, so the older sounds stay as they were."""
import numpy as np

ONCE = {'incursion_drone', 'storm_wind', 'tornado_roar', 'forge_run', 'anchor_hum', 'stabilizer_run', 'incursion_collapse', 'incursion_begin', 'incursion_phase', 'incursion_held', 'earth_shatter', 'breaker_charge', 'breaker_fire', 'forge_done', 'stabilizer_fail', 'rift_hum'}
OFTEN = {'thunder_near', 'thunder_far', 'rift_hit', 'ice_break', 'ice_drip', 'ice_grow', 'incursion_crack'}
HUGE = {'thunder_near', 'thunder_far', 'earth_shatter', 'breaker_fire', 'breaker_charge', 'incursion_collapse', 'tornado_roar'}
FAR = {'rift_open', 'rift_close', 'rift_hit', 'forge_stage', 'forge_done', 'stabilizer_run', 'stabilizer_fail', 'anchor_hum', 'forge_run', 'gate_cross'}
LOUD = {'rift_hum': .5, 'incursion_drone': .7, 'incursion_whisper': .6, 'anchor_hum': .45, 'forge_run': .6, 'ice_drip': .5, 'ice_grow': .55, 'storm_wind': .7, 'scan_ping': .6}


def extra(S, g):
    R = g['R'] = np.random.default_rng((3007, g['TAKE']))
    T, E, add, filt, sweep, noise, room, loop, clank, servo, wander, grains, off, SR = (g[k] for k in 'T E add filt sweep noise room loop clank servo wander grains off SR'.split())
    sin = lambda f, d, m=0, mf=1.: np.sin(2 * np.pi * f * T(d) + m * np.sin(2 * np.pi * mf * T(d)))
    def choir(d, notes, vib=.006):
        t = T(d); y = np.zeros(len(t))
        for f in notes:
            for k in range(3): p = 2 * np.pi * np.cumsum(f * (1 + vib * np.sin(2 * np.pi * (.21 + .13 * k) * t + k * 2)) * (1 + .003 * (k - 1))) / SR; y += sum(a * np.sin(h * p) for h, a in ((1, 1), (2, .42), (3, .24), (5, .08)))
        return y / len(notes) / 3
    back = lambda x: x[::-1]
    def rumble(d, lo, hi, when, n): return sum(np.pad(E(filt(noise(1.8), 'low', hi), .01 + .05 * R.random(), .3 + .5 * R.random()) * R.uniform(.4, 1), (i, 0))[:int(d * SR)] if False else place(d, int(when(R.random()) * SR), E(filt(noise(1.8), 'band', (lo, hi)), .01 + .06 * R.random(), .25 + .5 * R.random()) * R.uniform(.35, 1)) for i in range(n))
    def place(d, at, x): y = np.zeros(int(d * SR)); k = max(0, min(len(x), len(y) - at)); y[at:at + k] += x[:k]; return y

    S['rift_open'] = room(add((0, .9 * back(E(filt(noise(.9), 'band', (300, 5200)), .002, .3))), (.86, 1.1 * E(sweep(.8, 92, 31), .002, .25)), (.86, .6 * E(filt(noise(.5), 'high', 3000), .001, .07)), (.9, .35 * E(choir(1.6, (311, 329.6, 466)), .05, .5))), .45, .8)
    S['rift_close'] = room(add((0, .7 * E(sweep(.7, 240, 1900, 'tri', 2), .4)), (0, .6 * back(E(filt(noise(.7), 'band', (500, 7000)), .002, .25))), (.69, 1.3 * E(sweep(.5, 130, 34), .001, .14)), (.69, .7 * E(filt(noise(.3), 'high', 2600), .0006, .05)), (.72, .3 * E(sin(1318, .9) + .5 * sin(1975, .9), .004, .28))), .4, .6)
    d = 5.2; S['rift_hum'] = E(.5 * choir(d, (55, 58.3, 82.4)) + .25 * filt(noise(d), 'band', (700, 2600)) * wander(d, 1.4, .8) + .2 * sin(620, d, 3, .7) * wander(d, 2.2, .9), 1.2) * np.linspace(1, .0, int(d * SR)) ** .5
    S['rift_hit'] = room(add((0, .9 * E(sweep(.3, 900, 190, 'tri', .4), .001, .08)), (0, .8 * clank(.35, (1750, 2630, 3920, 5480), .11)), (0, .6 * E(filt(noise(.2), 'high', 4200), .0005, .04))), .35, .4)
    S['gate_cross'] = room(add((0, .9 * E(sweep(1.5, 70, 620, 'sin', .6), .25, .4)), (0, .7 * E(filt(noise(1.5), 'band', (250, 3800)), .5, .3)), (.55, .5 * E(choir(1.5, (440, 659, 880)), .1, .5)), (.5, .9 * E(sweep(.6, 150, 32), .002, .18))), .5, .9)
    S['incursion_begin'] = room(add((0, .9 * E(choir(7., (46.2, 49, 69.3, 98)), 2.2, 2.4)), (0, .5 * back(E(filt(noise(3.), 'band', (120, 1600)), .01, 1.1))), (3., 1.2 * E(sweep(2.6, 62, 24), .004, .8)), (3., .4 * E(choir(4., (622, 659, 932)), .4, 1.1))), .5, 1.2)
    d = 21.; S['incursion_drone'] = loop(.6 * choir(d, (36.7, 38.9, 55)) * wander(d, .2, .3) + .30 * choir(d, (146.8, 155.6, 220), .012) * wander(d, .28, .9) + .16 * filt(noise(d), 'band', (200, 1100)) * wander(d, .4, .8) + .05 * sin(1244, d, 6, .11) * wander(d, .5, 1.), 3.)
    S['incursion_phase'] = room(add((0, 1.2 * E(sweep(2.2, 120, 27, 'sin', .5), .004, .6)), (0, .7 * E(choir(4.2, (73.4, 77.8, 110, 155.6)), .03, 1.2)), (0, .5 * E(filt(noise(1.6), 'low', 1200), .004, .4)), (.9, .9 * E(sweep(1.8, 90, 25), .004, .5))), .5, 1.1)
    w = [(R.uniform(0, 1.7), R.uniform(.4, 1) * E(filt(noise(.16 + .1 * R.random()), 'band', (lo := R.uniform(900, 2400), lo * 1.9)), .03, .05)) for _ in range(16)]
    S['incursion_whisper'] = room(back(room(add(*w, (.2, .35 * E(choir(1.9, (233, 247, 349)), .7, .5))), .6, 1.)), .4, .9)
    S['incursion_crack'] = room(add((0, 1.1 * clank(.5, (1240, 2380, 3610, 5330), .12)), *[(R.uniform(.01, .5), R.uniform(.2, .8) * clank(.2, tuple(np.array((1900, 3100, 4700)) * R.uniform(.6, 1.5)), .03)) for _ in range(13)], (0, .9 * E(sweep(.6, 170, 40), .001, .15))), .5, .9)
    S['incursion_tremor'] = room(rumble(4.2, 24, 190, lambda u: u ** 1.5 * 2.6, 14) + .4 * np.pad(E(sweep(3.4, 46, 27), .5, .9), (0, int(4.2 * SR) - int(3.4 * SR))), .3, .8)
    S['incursion_held'] = room(add((0, .8 * E(choir(5.6, (146.8, 220, 293.7, 370)), .6, 2.)), (0, .8 * E(sweep(1.2, 40, 82), .3, .5)), *[(.5 + i * .17, .3 * E(sin(f, 1.6) + .3 * sin(2 * f, 1.6), .005, .5)) for i, f in enumerate((587.3, 740, 880, 1174.7, 1480))]), .5, 1.2)
    S['incursion_collapse'] = room(add((0, rumble(9., 22, 160, lambda u: 5.5 * u, 30)), (0, .8 * E(choir(9., (34.6, 36.7, 51.9, 73.4)), 3.5, 3.)), (3.4, .9 * back(E(filt(noise(3.), 'band', (150, 5000)), .002, .9))), (6.35, 1.8 * E(sweep(2.6, 110, 20), .002, .8)), (6.35, 1.2 * E(filt(noise(2.6), 'low', 2200), .002, .6))), .4, 1.2)
    S['earth_shatter'] = room(add((0, 1.6 * E(sweep(3., 95, 20), .002, .9)), (0, 1.1 * E(filt(noise(2.6), 'low', 1500), .002, .6)), *[(R.uniform(.1, 2.6), R.uniform(.2, .8) * E(filt(noise(.9), 'band', (90, 1400)), .004, .2)) for _ in range(16)], *[(R.uniform(0, 1.6), R.uniform(.15, .5) * clank(.4, tuple(np.array((700, 1660, 2900)) * R.uniform(.5, 1.5)), .09)) for _ in range(18)]), .5, 1.3)
    def crackle(d, n, k): return [(R.uniform(0, d), R.uniform(.2, 1) * k * E(filt(noise(.05), 'high', R.uniform(1200, 3600)), .0004, .008)) for _ in range(n)]
    S['thunder_near'] = room(add((0, 1.5 * E(filt(noise(.5), 'high', 900), .0006, .05)), *crackle(.45, 24, 1.1), (.02, 1.6 * E(sweep(1.4, 150, 28), .002, .35)), (.03, rumble(5., 26, 420, lambda u: u ** 1.7 * 3.6, 17))), .35, .9)
    S['thunder_far'] = room(rumble(7.5, 22, 150, lambda u: .2 + 5.4 * u, 19) * (.5 + .5 * np.sin(np.pi * np.linspace(.05, 1, int(7.5 * SR)))), .35, 1.1)
    d = 17.; S['storm_wind'] = loop(filt(noise(d), 'band', (140, 720)) * wander(d, .45, .7) + .35 * filt(noise(d), 'band', (900, 2400)) * wander(d, .8, .95) + .12 * sin(410, d, 9, .17) * wander(d, .6, 1.), 2.)
    d = 12.; t = T(d); S['tornado_roar'] = loop(np.tanh(1.7 * (filt(noise(d), 'band', (26, 210)) * (1 + .45 * np.sin(2 * np.pi * 3.1 * t) * wander(d, .5, .5)) * 2.4 + .5 * filt(noise(d), 'band', (260, 1500)) * wander(d, 1.1, .6))) + .2 * filt(noise(d), 'high', 2400) * wander(d, 1.6, .9), 1.5)
    S['ice_grow'] = room(add(*[(R.uniform(0, 1.1), R.uniform(.15, .8) * clank(.09, tuple(np.array((2900, 4700, 7100)) * R.uniform(.6, 1.35)), .012)) for _ in range(20)], (0, .25 * E(filt(noise(1.2), 'high', 5200), .4, .4)), (.3, .35 * E(sweep(.5, 520, 380, 'tri'), .1, .12) * np.sign(sin(37, .5)))), .25, .3)
    S['ice_break'] = room(add((0, .9 * clank(.25, (2100, 3650, 5900), .05)), (0, .7 * E(filt(noise(.2), 'high', 3000), .0006, .04)), *[(R.uniform(.03, .6), R.uniform(.2, .7) * clank(.12, tuple(np.array((2700, 4400, 6900)) * R.uniform(.6, 1.4)), .018)) for _ in range(14)]), .25, .35)
    S['ice_drip'] = room(add(*[(R.uniform(0, .5), R.uniform(.4, 1) * E(sweep(.07, (f := R.uniform(900, 1700)), f * 1.7), .002, .018)) for _ in range(3)]), .4, .35)
    d = 11.; t = T(d); S['forge_run'] = loop(.5 * (sin(50, d) + .5 * sin(100, d, .4) + .3 * sin(150, d)) * wander(d, .3, .3) + .32 * filt(noise(d), 'band', (300, 1500)) * (1 + .5 * np.sin(2 * np.pi * 1.0 * t)) * wander(d, .6, .5) + .18 * filt(noise(d), 'band', (2600, 6400)) * (np.sin(2 * np.pi * .5 * t) > .3) * wander(d, 2, .7) + .07 * sin(1870, d, 2, 3.) * wander(d, .9, .9), 1.)
    S['forge_arm'] = room(add((0, servo(.9, 120, 260)), (.1, .6 * E(filt(sweep(.8, 48, 88, 'saw'), 'low', 520), .06)), (.82, .9 * clank(.3, (230, 560, 1090, 1890), .09)), (.84, .5 * E(filt(noise(.3), 'high', 2600), .002, .07))), .3, .4)
    S['forge_stage'] = room(add((0, 1.2 * clank(.6, (180, 437, 860, 1530), .18)), (0, 1. * E(sweep(.6, 120, 36), .001, .17)), (.1, .7 * E(filt(noise(1.1), 'band', (400, 4200)), .02, .28)), (.4, .4 * E(sweep(1., 220, 880), .2, .3))), .4, .6)
    S['forge_done'] = room(add((0, 1. * clank(.6, (164, 392, 784, 1318), .2)), *[(.15 + i * .13, .5 * E(sin(f, 1.4) + .35 * sin(2 * f, 1.4), .005, .42)) for i, f in enumerate((293.7, 440, 587.3, 880, 1174.7))], (.1, .8 * E(sweep(1.2, 44, 132, 'sin', .6), .2, .4))), .4, .7)
    S['scan_ping'] = room(add((0, .7 * E(sin(1568, .9), .003, .2)), (.0, .4 * E(sweep(.6, 3136, 1568), .003, .09)), (.34, .28 * E(sin(1568, .8), .003, .2)), (.64, .12 * E(sin(1568, .7), .003, .2))), .5, .9)
    d = 9.; S['anchor_hum'] = loop(.6 * choir(d, (73.4, 110, 146.8), .003) + .2 * sin(880, d, 1.5, .5) * wander(d, .5, .6) + .12 * filt(noise(d), 'band', (400, 1200)) * wander(d, .7, .6), 1.2)
    d = 13.; t = T(d); S['stabilizer_run'] = loop(.6 * np.tanh(2 * sin(55, d, 1.1, 27.5)) * (.75 + .25 * np.sin(2 * np.pi * 2 * t)) + .4 * choir(d, (220, 277.2, 329.6, 440), .004) * wander(d, .4, .4) + .2 * filt(noise(d), 'band', (900, 3600)) * (.5 + .5 * np.sin(2 * np.pi * 2 * t)) ** 3, 1.2)
    S['stabilizer_fail'] = room(add((0, 1. * E(sweep(2.2, 620, 30, 'saw', .6) * .5 + sweep(2.2, 310, 26, 'sin', .6), .01, .8)), (0, .9 * clank(.5, (210, 530, 990, 2100), .14)), *[(R.uniform(.05, 1.5), R.uniform(.3, .9) * E(filt(noise(.12), 'high', 1800), .001, .03)) for _ in range(12)], (.1, .6 * E(filt(noise(1.6), 'low', 900), .01, .5))), .4, .7)
    d = 6.; S['breaker_charge'] = E(.5 * sweep(d, 30, 420, 'saw', 1.7) * .5 + .6 * sweep(d, 60, 840, 'sin', 1.7) + .3 * sweep(d, 180, 3360, 'tri', 2.2) * np.linspace(0, 1, int(d * SR)) ** 2 + .35 * filt(noise(d), 'band', (400, 5200)) * np.linspace(0, 1, int(d * SR)) ** 2, 2.) * (1 + .35 * np.sin(2 * np.pi * np.cumsum(np.linspace(3, 46, int(d * SR))) / SR))
    d = 6.5; S['breaker_fire'] = room(add((0, 1.9 * E(sweep(2.4, 170, 22, 'sin', .5), .001, .7)), (0, 1.2 * E(filt(noise(1.4), 'band', (300, 7000)), .001, .2)), (.05, E(np.tanh(3 * sin(41, d, 2.2, 82)) * .8 + .5 * filt(noise(d), 'band', (160, 3400)) + .25 * sin(990, d, 4, 13), .05, 2.6))), .4, 1.)
