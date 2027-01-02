"""Sounds of the liquid suit: heavy, wet, metallic. A generator of its own, so the older sounds stay as they were; `python liquid_sounds.py` only writes these."""
import numpy as np

ONCE = set()
OFTEN = {'liquid_hit', 'strands_grab'}
HUGE, FAR = set(), set()
LOUD = {'liquid_flow': .76, 'liquid_retract': .72, 'liquid_open': .55, 'liquid_close': .55, 'liquid_hit': .55, 'strands': .8, 'strands_grab': .7}


def extra(S, g):
    R = g['R'] = np.random.default_rng((5100, g['TAKE']))
    T, E, add, filt, sweep, noise, room, clank, wander, flow, off, SR = (g[k] for k in 'T E add filt sweep noise room clank wander flow off SR'.split())
    def blob(f, d, up=1.7):                                    # one thick bubble: a short tone that rises as it closes
        t = T(d); return np.sin(2 * np.pi * np.cumsum(f * (1 + (up - 1) * (t / d) ** 1.6)) / SR) * np.exp(-t / d * 3.4) * np.minimum(1, t / .003)
    def pour(d, n, lo, hi, when):                              # many of them, large ones below small ones
        y = np.zeros(int((d + .3) * SR)); k = 0
        while k < n:
            u = R.random()
            if R.random() > when(u): continue
            f = lo * (hi / lo) ** (R.random() ** 1.4); x = blob(f, np.clip(22 / f, .018, .14) * R.uniform(.8, 1.5), R.uniform(1.25, 2.3)) * (lo / f) ** .35 * R.uniform(.3, 1); i = int(u * d * SR); y[i:i + len(x)] += x; k += 1
        return y / 3.2
    def sing(d, path, k=1.):                                   # the metal itself: glassy partials that bend with the flow
        t = T(d); f = np.interp(t / d, np.linspace(0, 1, len(path)), path); y = 0
        for q, a in ((1, 1.), (2.76, .5), (5.40, .26), (8.93, .12)): y = y + a * np.sin(2 * np.pi * np.cumsum(f * q * (1 + .004 * np.sin(2 * np.pi * (4.1 + q) * t + q))) / SR)
        return y * k * wander(d, 3, .35) / 1.9
    bell = lambda c, w: lambda u: np.exp(-((u - c) / w) ** 2)
    def whip(d, lo, hi):                                       # a wire through the air
        t = T(d); return filt(noise(d), 'band', (lo, hi)) * np.sin(np.pi * np.clip(t / d, 0, 1)) ** 3
    q = off(.07); S['liquid_flow'] = room(add(
        (0, .9 * E(sweep(.3, 150 * q, 52, 'sin', .6), .004, .09)), (.02, .75 * pour(2.0, 74, 130 * q, 1500, lambda u: .25 + bell(.2, .2)(u) + .6 * bell(.7, .2)(u))),
        (0, .55 * E(flow(2.2, [240 * q, 620 * q, 420 * q, 980 * q, 760 * q, 1500 * q], .22) * wander(2.2, 4, .4), .2)), (.08, .20 * E(sing(2.1, [310 * q, 520 * q, 430 * q, 760 * q, 640 * q]), .5)),
        (.0, .38 * E(sweep(2.1, 40 * q, 84 * q, 'sin', .8) * wander(2.1, 3, .25), .4)), (2.02, .8 * E(sweep(.22, 190, 62, 'sin', .6), .002, .06)), (2.04, .22 * E(sing(.8, [1180 * q, 1170 * q]), .002, .22))), .26, .36)
    q = off(.07); S['liquid_retract'] = room(add(
        (0, .22 * E(sing(1.5, [820 * q, 560 * q, 610 * q, 300 * q]), .05)), (.0, .75 * pour(1.4, 52, 120 * q, 1300, lambda u: .2 + bell(.25, .25)(u) + .8 * bell(.85, .15)(u))),
        (0, .55 * E(flow(1.6, [1500 * q, 900 * q, 1100 * q, 480 * q, 230 * q], .22) * wander(1.6, 4, .4), .06)), (0, .35 * E(sweep(1.5, 92 * q, 40 * q), .15)),
        (1.38, .9 * E(sweep(.22, 74, 260, 'sin', .5), .02, .07)), (1.56, .7 * E(blob(210 * q, .16, 2.4), .002, .09))), .26, .34)
    q = off(.10); S['liquid_open'] = room(add((0, .8 * pour(.55, 17, 240 * q, 1900, bell(.4, .4))), (0, .6 * E(flow(.62, [1300 * q, 800 * q, 420 * q], .2), .04, .28)), (0, .16 * E(sing(.7, [980 * q, 620 * q]), .03, .25)), (.48, .5 * E(blob(330 * q, .12, 2.1), .002, .06))), .2, .24)
    q = off(.10); S['liquid_close'] = room(add((0, .8 * pour(.5, 17, 220 * q, 1700, bell(.55, .4))), (0, .6 * E(flow(.6, [420 * q, 900 * q, 1500 * q], .2), .05, .25)), (0, .16 * E(sing(.7, [560 * q, 1020 * q]), .05, .25)), (.46, .6 * E(sweep(.14, 230, 84), .002, .045)), (.47, .15 * E(sing(.5, [1480 * q, 1470 * q]), .002, .16))), .2, .24)
    q = off(.16); S['liquid_hit'] = room(add((0, .8 * E(sweep(.16, 260 * q, 70), .001, .04)), (0, .5 * E(filt(noise(.1), 'band', (700, 5200)), .0006, .014)), (.01, .9 * pour(.3, 11, 260 * q, 2400, bell(.1, .5))), (0, .22 * E(sing(.5, [1350 * q, 1290 * q]), .001, .10))), .18, .2)
    q = off(.08); S['strands'] = room(add((0, .9 * E(sweep(.3, 120 * q, 46), .002, .09)), *[(i * .035 + R.uniform(0, .03), R.uniform(.5, .9) * whip(R.uniform(.16, .30), R.uniform(500, 1300), R.uniform(3200, 7600))) for i in range(6)],
        (.0, .7 * pour(.5, 15, 170 * q, 1500, bell(.2, .4))), (.02, .28 * E(sing(.9, [420 * q, 1250 * q, 1150 * q]), .03, .3)), (.20, .5 * E(sweep(.5, 76, 128, 'tri'), .05, .2))), .24, .3)
    q = off(.14); S['strands_grab'] = room(add((0, .9 * E(sweep(.2, 210 * q, 58), .001, .05)), (0, .55 * clank(.18, (540 * q, 1390 * q, 2480 * q), .035)), (.015, .6 * pour(.28, 9, 220 * q, 1800, bell(.2, .5))), (.02, .5 * whip(.14, 900, 5200)), (0, .2 * E(sing(.5, [760 * q, 700 * q]), .001, .13))), .2, .24)


def one(take):
    """only these sounds, for one take"""
    import build_sounds as b
    def only(): S = {}; extra(S, vars(b)); return S
    b.build = only; return b.cook(take)


if __name__ == '__main__':
    import json
    import build_sounds as b
    from multiprocessing import Pool
    with Pool(5) as pool: made = pool.map(one, range(5))
    js = json.load(open(f'{b.ROOT}/sounds.json'))
    for k in made[0]: js[k] = {'sounds': [{'name': f'orbitwright:{k}{i + 1}'} for i in range(b.takes(k))], 'subtitle': f'subtitles.orbitwright.{k}'}
    json.dump(js, open(f'{b.ROOT}/sounds.json', 'w'), indent=1); print({k: round(v, 2) for k, v in made[0].items()})
