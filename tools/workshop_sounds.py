"""Sounds of worn armour, the workshop robot and its dock, the gate in the sky and the end of a world. A generator of their own, so the older sounds stay as they were."""
import numpy as np

ONCE = {'portal_open', 'portal_close', 'portal_hum', 'world_break', 'new_earth'}
OFTEN = {'suit_scratch', 'nano_shed', 'bot_move', 'bot_chirp', 'bot_weld', 'portal_pulse', 'ground_lift'}
HUGE = {'portal_open', 'portal_close', 'world_break', 'portal_pulse'}
FAR = {'ground_lift'}
LOUD = {'suit_scratch': .6, 'nano_shed': .5, 'bot_move': .42, 'bot_chirp': .5, 'bot_proud': .5, 'bot_sad': .5, 'bot_weld': .5, 'bot_spray': .6, 'dock_plug': .7, 'portal_hum': .6, 'ground_lift': .75, 'new_earth': .7}


def extra(S, g):
    R = g['R'] = np.random.default_rng((4021, g['TAKE'])); take = g['TAKE']
    T, E, add, filt, sweep, noise, room, loop, clank, servo, wander, grains, off, SR = (g[k] for k in 'T E add filt sweep noise room loop clank servo wander grains off SR'.split())
    def choir(d, notes, vib=.005):
        t = T(d); y = np.zeros(len(t))
        for f in notes:
            for k in range(3): p = 2 * np.pi * np.cumsum(f * (1 + vib * np.sin(2 * np.pi * (.19 + .11 * k) * t + k * 2.1)) * (1 + .003 * (k - 1))) / SR; y += sum(a * np.sin(h * p) for h, a in ((1, 1), (2, .40), (3, .20), (4, .08)))
        return y / len(notes) / 3
    back = lambda x: x[::-1]
    def tone(d, f0, f1, wob=0, rate=18): t = T(d); p = 2 * np.pi * np.cumsum(f0 * (f1 / f0) ** (t / d) * (1 + wob * np.sin(2 * np.pi * rate * t))) / SR; return .7 * np.sin(p) + .22 * np.sin(2 * p) + .12 * np.tanh(4 * np.sin(p))
    def scrape(d, f):                                                                        # metal dragged over metal: chatter through ringing resonances
        t = T(d); c = (np.sin(2 * np.pi * np.cumsum(R.uniform(70, 130) * (1 + .5 * np.sin(2 * np.pi * R.uniform(3, 7) * t))) / SR) > .2).astype(float)
        x = noise(d) * (.35 + c); return sum(filt(x, 'band', (q * .94, q * 1.06)) * a for q, a in ((f, 1.), (f * 1.52, .8), (f * 2.41, .7), (f * 3.3, .4)))

    f = R.uniform(1250, 1900); S['suit_scratch'] = room(add((0, .8 * clank(.12, (640, 1710, 2900), .03)), (.01, 1.5 * E(scrape(.34, f), .03, .12)), (.03, .5 * E(filt(noise(.3), 'high', 5000), .01, .07))), .2, .2)
    S['nano_shed'] = add((0, .5 * E(tone(.16, 2100, 620, .2, 60), .002, .05)), (.01, .9 * grains(.55, 260, 1800, 7200, lambda u: np.exp(-u * 4))), (0, .35 * E(filt(noise(.25), 'band', (900, 4200)), .002, .05)))
    a = R.uniform(190, 300); S['bot_move'] = add((0, servo(R.uniform(.22, .42), a, a * R.uniform(1.3, 2.1))), (.02, .2 * clank(.1, (900, 2100), .02)))
    # a few clear, curious whistles; each take asks something else
    notes = [(0, 820, 1240), (1, 1240, 980), (2, 980, 1560), (3, 760, 1480), (4, 1480, 1120)]; i = take % 5; seq = [notes[i], notes[(i + 2) % 5], notes[(i + 3) % 5]][:2 + take % 2]; t0 = 0; parts = []
    for _, lo, hi in seq: d = R.uniform(.09, .19); parts.append((t0, .6 * E(tone(d, lo, hi, .012), .008, .2))); t0 += d + R.uniform(.02, .06)
    S['bot_chirp'] = room(filt(add(*parts), 'low', 5200), .14, .15)
    S['bot_proud'] = room(filt(add(*[(k * .11, .6 * E(tone(.10 if k < 3 else .30, q, q * 1.04, .02 if k == 3 else 0), .006, .16)) for k, q in enumerate((784, 988, 1175, 1568))]), 'low', 5600), .16, .18)
    S['bot_sad'] = room(filt(add((0, .6 * E(tone(.26, 720, 560, .01), .01, .2)), (.32, .6 * E(tone(.55, 560, 300, .03, 7), .02, .3))), 'low', 3800), .16, .2)
    d = R.uniform(.7, 1.); t = T(d); S['bot_weld'] = E(filt(noise(d) * (R.random(len(t)) > .6) * (.5 + .5 * np.sign(np.sin(2 * np.pi * 100 * t + 2 * np.sin(2 * np.pi * 13 * t)))), 'band', (1400, 7800)) + .25 * np.tanh(3 * np.sin(2 * np.pi * 100 * t)), .01) * wander(d, 6, .5)
    d = 1.3; S['bot_spray'] = E(filt(noise(d), 'band', (600, 6800)) * wander(d, 5, .3), .03, .7) + .3 * np.pad(clank(.12, (700, 1900), .03), (0, int(d * SR) - len(clank(.12, (700, 1900), .03))))[:int(d * SR)]
    S['dock_plug'] = room(add((0, .8 * clank(.2, (360, 980, 2050), .05)), (.05, .6 * servo(.2, 260, 140)), (.22, 1. * clank(.22, (520, 1480, 2600), .05)), (.26, .35 * E(tone(.5, 110, 220), .02, .25))), .2, .2)

    d = 7.; S['portal_open'] = room(add((0, .8 * back(E(filt(noise(3.2), 'band', (140, 2600)), .01, 1.1))), (0, .8 * E(choir(7., (41.2, 61.7, 82.4)), 2.6, 2.2)), (3.1, 1.5 * E(sweep(2.8, 78, 23), .003, .9)), (3.1, .7 * E(filt(noise(2.4), 'low', 1300), .003, .5)), (3.15, .45 * E(choir(3.8, (329.6, 493.9, 659.3, 987.8)), .25, 1.4)), (3.2, .4 * E(filt(noise(3.6), 'band', (900, 5200)) * wander(3.6, 7, .6), .3, 1.3))), .5, 1.3)
    S['portal_close'] = room(add((0, .7 * E(sweep(1.7, 130, 1500, 'tri', 2), .9)), (0, .7 * back(E(filt(noise(1.7), 'band', (300, 5600)), .002, .5))), (1.68, 1.5 * E(sweep(1.8, 96, 24), .002, .5)), (1.7, .4 * E(choir(2.2, (493.9, 659.3, 830.6)), .05, .9))), .5, 1.1)
    d = 17.; S['portal_hum'] = loop(.6 * choir(d, (41.2, 61.7, 82.4)) * wander(d, .25, .3) + .22 * filt(noise(d), 'band', (260, 1500)) * wander(d, .9, .8) + .16 * choir(d, (246.9, 329.6), .011) * wander(d, .3, .9), 3.)
    S['portal_pulse'] = room(add((0, 1.2 * E(sweep(1.5, 88 * R.uniform(.9, 1.1), 27), .004, .42)), (0, .5 * E(filt(noise(1.1), 'band', (200, 2400)), .03, .25)), (.04, .30 * E(choir(1.8, (R.choice([329.6, 392., 440.]), 659.3)), .08, .6))), .5, 1.)
    def crunch(d, n): y = np.zeros(int(d * SR)); [y.__setitem__(slice(i, i + len(x)), y[i:i + len(x)] + x) for i, x in ((int(R.random() ** 1.6 * (d - .2) * SR), E(filt(noise(.16), 'band', (R.uniform(120, 300), R.uniform(900, 3200))), .001, R.uniform(.015, .05)) * R.uniform(.3, 1)) for _ in range(n))]; return y
    S['ground_lift'] = room(add((0, 1.1 * crunch(1.3, 34)), (0, .9 * E(filt(noise(1.5), 'low', 240), .15, .5)), (.1, .4 * E(sweep(1.4, 46, 92), .4, .5))), .35, .6)
    d = 9.; S['world_break'] = room(add((0, .8 * back(E(filt(noise(1.1), 'low', 900), .01, .4))), (1.05, 2. * E(sweep(5.5, 74, 17), .002, 1.7)), (1.05, 1.1 * E(filt(noise(6.5), 'low', 420), .004, 1.7)), (1.1, .5 * crunch(5., 130)), (1.3, .5 * E(choir(7., (30.9, 46.2, 49.)), 1.2, 2.4)), (2.4, .9 * E(sweep(3.5, 52, 19), .01, 1.2))), .45, 1.6)
    S['new_earth'] = room(add((0, .55 * E(choir(5., (130.8, 196., 261.6)), 1.1, 2.)), (.5, .45 * E(choir(4.6, (329.6, 392., 523.3)), .9, 1.9)), (1.2, .35 * E(choir(4., (659.3, 784.)), .8, 1.6))), .5, 1.2)
