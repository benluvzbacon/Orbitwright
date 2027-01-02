"""The suits as blocky armour that follows the player's own boxes.

Every limb is built from the skin outwards: a fitted under-layer .3 units off the skin (just clear of the second skin layer),
armour bands around the whole limb, then raised plates. Nothing ever sits inside the player.
Front plates and masks are pixel maps (meshlib.relief): one character is half a unit, its letter picks paint and height.
"""
from meshlib import Mesh, Mat, F_BASE

UNDER = .3
# player boxes in authoring space: x0, x1, y0, y1, z0, z1
# (arms and legs differ by a hair in depth so that overlapping plates never share a plane)
HEAD, BODY, ARM, LEG = (-4, 4, 24, 32, -4, 4), (-4, 4, 12, 24, -2, 2), (4, 8, 12, 24, -2.03, 2.03), (-.1, 3.9, 0, 12, -1.97, 1.97)


def mats(pri, sec, met=(136, 140, 148), dark=(40, 41, 47), under=(27, 28, 33), glow=(150, 232, 255), core=(240, 253, 255), eye=None, gloss=.4, wear=0., noise=.026, rust=0., wearc=(196, 196, 200), **extra):
    k = dict(gloss=gloss, wear=wear, noise=noise, brush=.018, hi=.24, lo=.34, grad=.05, wearc=wearc)
    return dict(pri=Mat(pri, rust=rust, **k), sec=Mat(sec, rust=rust * .8, **k), met=Mat(met, **{**k, 'gloss': gloss * .9}), dark=Mat(dark, noise=.05, brush=.02, hi=.3, lo=.3, gloss=.08),
                under=Mat(under, noise=.07, brush=.05, hi=.25, lo=.3, gloss=.03, grad=.02), glow=Mat(glow, glow=True), core=Mat(core, glow=True), eye=Mat(eye or core, glow=True), rin=Mat((26, 48, 60), gloss=.1), **extra)


def key(p=.62, step=.27, **more):
    """letters of the pixel maps: case and letter give paint and height"""
    k = {'#': ('dark', p - .17), 'd': ('dark', p), 'D': ('dark', p + step), 'r': ('met', p + step * 2.1), 'k': ('rin', p + step), 'g': ('glow', p + step * 1.5), 'w': ('core', p + step * 1.7), 'l': ('glow', p + step * .7), 'e': ('eye', p - .1), 'x': ('dark', p - .1), 'c': ('pri', p - .12)}
    for (a, b, c), m in ((('p', 'P', 'Q'), 'pri'), (('s', 'S', 'T'), 'sec'), (('m', 'M', 'N'), 'met')): k.update({a: (m, p), b: (m, p + step), c: (m, p + step * 2)})
    return {**k, **more}


class Part:
    """one player box and the plates on it"""

    def __init__(s, m, bone, b, inner=None): s.m, s.bone, s.b, s.inner = m, bone, b, inner

    def _order(s, h, y): return h * .6 + .4 * (y - s.b[2]) / (s.b[3] - s.b[2]) * .5

    def under(s, bone=None, skip='', wipe=None, cell=1.5, dec=None):
        x0, x1, y0, y1, z0, z1 = s.b; i = UNDER; st = s.m.mark(); s.m.at(bone or s.bone)
        ribs = dec or {f: [('h', a) for a in (.12, .37, .62, .87)] for f in 'fkrl'}
        s.m.box(x0 - i, x1 + i, y0 - i, y1 + i, z0 - i, z1 + i, 'under', skip=skip, decals=ribs, order=0); s.m.split(st, cell)
        for q in s.m.quads[st:]:
            c = q['v'].mean(0); q['flags'] |= F_BASE; q['wipe'] = float(min(1, max(0, (wipe or (lambda p: (y1 - p[1]) / (y1 - y0)))(c))))

    def wrap(s, y0, y1, h, mat, skip='', bone=None, front=0., back=0., out=0., **k):
        """band around the whole limb"""
        x0, x1, _, _, z0, z1 = s.b; s.m.at(bone or s.bone); k.setdefault('order', s._order(h, y0))
        s.m.box(x0 - h if s.inner is None else max(s.inner, x0 - h), x1 + h + out, y0, y1, z0 - h - back, z1 + h + front, mat, skip=skip, **k)

    def plate(s, f, u0, u1, v0, v1, h, mat, low=.2, bone=None, **k):
        """raised plate on one face. f/k: u = x; r/l (outer/inner): u = z; t/b: u = x, v = z"""
        x0, x1, y0, y1, z0, z1 = s.b; s.m.at(bone or s.bone); k.setdefault('order', s._order(h, v0 if f not in 'tb' else y1))
        X = {'f': (u0, u1, v0, v1, z1 + low, z1 + h), 'k': (u0, u1, v0, v1, z0 - h, z0 - low), 'r': (x1 + low, x1 + h, v0, v1, u0, u1), 'l': (x0 - h, x0 - low, v0, v1, u0, u1), 't': (u0, u1, y1 + low, y1 + h, v0, v1), 'b': (u0, u1, y0 - h, y0 - low, v0, v1)}[f]
        s.m.box(*X, mat, skip={'f': 'k', 'k': 'f', 'r': 'l', 'l': 'r', 't': 'b', 'b': 't'}[f] + k.pop('skip', ''), **k)

    def art(s, f, left, top, rows, K, bone=None, **k):
        x0, x1, y0, y1, z0, z1 = s.b; s.m.at(bone or s.bone); s.m.relief(f, left, top, rows, K, {'f': z1, 'k': z0, 'r': x1, 'l': x0, 't': y1, 'b': y0}[f], **k)


def start(name, mt, pivot_y=28.2, elbow=17.5, knee=6., nano=False):
    m = Mesh(name, mt, density=2); m.nano = nano
    m.bone('head', (0, 24, 0)); m.bone('faceplate', (0, pivot_y, 0), 'head'); m.bone('body', (0, 24, 0)); m.bone('flap_left', (2.4, 22.4, -2.7), 'body')
    m.bone('left_arm', (5, 22, 0)); m.bone('left_forearm', (6, elbow, 0), 'left_arm'); m.bone('left_leg', (1.9, 12, 0)); m.bone('left_shin', (1.9, knee, 0), 'left_leg'); m.bone('calf_left', (1.9, 4.8, -2.6), 'left_shin')
    m.H, m.B, m.A, m.L = Part(m, 'head', HEAD), Part(m, 'body', BODY), Part(m, 'left_arm', ARM), Part(m, 'left_leg', LEG, inner=.02); c = 1.35 if nano else 1.5
    # the hood leaves the face to the mask, so an open mask shows the pilot
    m.H.under(skip='f', wipe=lambda p: (p[1] - 24) / 8, cell=c)
    st = m.mark(); m.at('head')                                  # rim around the face opening; the opening itself belongs to the mask
    for a in ((-4.3, -3.5, 23.7, 32.3), (3.5, 4.3, 23.7, 32.3), (-3.5, 3.5, 23.7, 24.5), (-3.5, 3.5, 31.5, 32.3)): m.box(*a, 4.02, 4.3, 'under', skip='lrtbk', order=0)
    m.at('faceplate'); m.box(-3.5, 3.5, 24.5, 31.5, 4.02, 4.3, 'under', skip='lrtb', order=0); m.split(st, c)
    for q in m.quads[st:]: q['flags'] |= F_BASE; q['wipe'] = float(min(1, max(0, (q['v'].mean(0)[1] - 24) / 8)))
    m.B.under(wipe=lambda p: abs(p[1] - 19.5) / 7.5, cell=c); return m


def limbs(m):
    """Under-layer of arm and leg. Below the joint it belongs to the forearm and the shin, so that a closed suit can bend its elbows and
    knees; a dark ball of a joint, hidden inside the player's own limb, fills the gap that opens there."""
    c = 1.35 if m.nano else 1.5; st = m.mark(); m.A.under(cell=c); m.L.under(wipe=lambda p: p[1] / 12, cell=c)
    for q in m.quads[st:]:
        low = 'left_forearm' if q['bone'] == 'left_arm' else 'left_shin'
        if q['v'].mean(0)[1] < m.bones[low][0][1]: q['bone'] = low
    st = m.mark(); e, k = m.bones['left_forearm'][0][1], m.bones['left_shin'][0][1]
    m.at('left_arm'); m.box(4.08, 7.92, e - 1.8, e + 1.8, -1.92, 1.92, 'under', order=0); m.at('left_leg'); m.box(.04, 3.82, k - 1.8, k + 1.8, -1.9, 1.9, 'under', order=0)
    for q in m.quads[st:]: q['flags'] |= F_BASE; q['wipe'] = .5


def done(m, start):
    m.mirror(start)
    a, l = (9.2, 3.6) if m.name == 'mk_44' else (6, 1.95); m.axis = dict(head=0, body=0, left_arm=a, left_forearm=a, right_arm=-a, right_forearm=-a, left_leg=l, left_shin=l, right_leg=-l, right_shin=-l)
    if m.nano: m.split(0, 1.5)                                   # small cells for the nanite front
    return m


def helmet(m, shell='pri', side=None, face=None, K=None, frame=None, chin=None, top=(), sides=None, back=None, h=.5, ear='met', vents=True):
    """box helmet with a frame around the face opening and a mask plate in front of it"""
    H, frame, chin = m.H, frame or shell, chin or shell; m.at('head'); dc = {'t': list(top), 'k': [('h', .3), ('v', .5)], **(back and {'k': back} or {})}
    m.box(-4 - h, 4 + h, 23.6, 32 + h, -4 - h, 4 + h, shell, skip='fb', mats={'r': side or shell, 'l': side or shell}, decals={**dc, 'r': sides or [('h', .72)], 'l': [(d[0], 1 - d[3], d[2], 1 - d[1], *d[4:]) if d[0] in ('rect', 'vent') else (d[0], 1 - d[1]) if d[0] == 'v' else d for d in (sides or [('h', .72)])]}, order=.2)
    m.box(-4 - h, 4 + h, 23.6, 23.75, -4 - h, 4 + h, 'dark', skip='tfkrl', order=.1)
    for s in (-1, 1): a, b = sorted((s * 3.5, s * (4 + h))); m.box(a, b, 23.6, 31.5, 4.1, 4 + h, frame, skip='k' + ('r' if s > 0 else 'l'), order=.25)
    m.box(-4 - h, 4 + h, 31.5, 32 + h, 4.1, 4 + h, shell, skip='kltr', order=.25); m.box(-3.5, 3.5, 23.6, 24.5, 4.1, 4 + h, chin, skip='klr', order=.25)
    H.art('f', -3.5, 31.5, face, K or key(), bone='faceplate', floor=.32, along=.5)
    m.at('faceplate'); m.box(-3.5, 3.5, 24.5, 31.5, 4.25, 4.32, 'dark', skip='flrtb', order=.6)                  # inside of the mask
    st = m.mark()
    if ear: H.plate('r', -1.5, 1., 26.6, 29.1, .85, ear, decals={'r': [('rect', .28, .28, .72, .72, 'dark')]}); H.plate('r', -.75, .25, 27.35, 28.35, .98, 'dark')
    m.mirror(st)
    if vents: m.H.plate('k', -2, 2, 24.6, 26.8, .8, 'dark', decals={'k': [('vent', .08, .1, .92, .95, 3)]})


ROUND = ('..rr', '.rgg', 'rgkk', 'rgkw', 'rgkw', 'rgkk', '.rgg', '..rr')
TRI = ('rrrrr', 'rgggg', '.rgww', '.rgww', '..rgw', '..rgg', '...rg', '....r')


def inset(rows, art, row):
    """stamps the light in the chest into the centre of a half chest map; '.' keeps what is below"""
    rows = [list(r) for r in rows]
    for i, a in enumerate(art):
        for j, ch in enumerate(a):
            if ch != '.': rows[row + i][len(rows[0]) - len(a) + j] = ch
    return tuple(''.join(r) for r in rows)


def torso(m, front, K=None, shell='pri', side=None, back=None, belt='pri', belt_h=.72, reactor=ROUND, row=4, h=.5, buckle=None):
    B = m.B; side = side or shell; m.at('body')
    m.box(-4 - h, 4 + h, 11.7, 24.4, -2.6, 2.3, shell, skip='f', mats={'r': side, 'l': side, 'b': 'dark'}, decals={'r': [('h', .48), ('vent', .2, .1, .8, .4, 3)], 'l': [('h', .48), ('vent', .2, .1, .8, .4, 3)], 'k': back or [('h', .5), ('v', .5)]}, order=.2)
    B.art('f', -4 - h, 24.4, inset(front, reactor, row) if reactor else front, K or key(), floor=.3, along=.2)
    if belt: B.wrap(11.6, 13, belt_h, belt, skip='', decals={'f': [('v', .3), ('v', .68)], 'k': [('v', .3), ('v', .68)]}); B.plate('f', -1, 1, 11.4, 13.2, belt_h + .22, buckle or 'met', decals={'f': [('h', .5)]})


def palm(m, ring='met', x=6., w=3):
    """pulsar in the palm: bottom of the hand"""
    rows = ('.rr', 'rgg', 'rgw') if w == 3 else ('..rr', '.rgg', 'rggw', 'rgww'); rows = rows + rows[::-1]; m.at('left_forearm')
    m.relief('b', x - w * .5, w * .5, rows, {'r': (ring, .66), 'g': ('glow', .56), 'w': ('core', .56)}, m.A.b[2], along=.6)


def sole(m, x=1.95, z=0., glow='glow', ring='met', mat='dark'):
    m.at('left_shin'); rows = ('.rrr', 'rggg', 'rgww', 'rgww'); rows = rows + rows[::-1]; m.relief('b', x - 2, z + 2, rows, {'r': (ring, .5), 'g': (glow, .44), 'w': ('core', .44)}, 0, along=.6)


def hand(m, mat='pri', knuckle='sec', h=.5, y=14.2):
    """gauntlet hand with finger lines and a knuckle guard"""
    m.A.wrap(11.5, y, h, mat, bone='left_forearm', mats={'b': 'dark'}, decals={'f': [('v', .5)], 'k': [('v', .5)], 'r': [('v', .25), ('v', .5), ('v', .75)], 'l': [('v', .5)]})
    if knuckle: m.A.plate('r', -1.75, 1.75, 12.6, 13.9, h + .3, knuckle, bone='left_forearm', decals={'r': [('v', .25), ('v', .5), ('v', .75)]})


def boot(m, mat='pri', trim='sec', h=.62, toe=.75, top=2.2, cap=None):
    L = m.L; L.wrap(-.35, top, h, mat, bone='left_shin', front=toe, mats={'b': 'dark'}, decals={'r': [('h', .3)], 'f': [('h', .35)]})
    L.plate('f', .5, 3.4, -.3, 1.2, h + toe + .3, cap or trim, low=h, bone='left_shin'); L.plate('k', .8, 3.1, -.3, 1.7, h + .35, trim, bone='left_shin')


# ------------------------------------------------------------------------------------------------ the suits
def mk_1():
    """Hand-forged: welded scrap plate, rivets, leather, a flamethrower on one arm and a rocket tube on the other."""
    m = start('mk_1', mats((128, 124, 116), (98, 93, 88), met=(158, 153, 144), dark=(46, 43, 41), under=(74, 52, 36), gloss=.14, wear=.05, wearc=(182, 178, 168), rust=.36, noise=.06, eye=(232, 176, 96), glow=(190, 236, 255),
                             tank=Mat((124, 44, 32), noise=.06, wear=.1, rust=.3, gloss=.12), brass=Mat((160, 124, 62), gloss=.25, wear=.05), flame=Mat((255, 150, 40), glow=True)))
    riv = lambda x=3, y=3: [('rivets', 1, x, y)]
    K = key(p=.75, step=.3); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', face=('PPPPPPP', 'PmppmpP', 'PPPPPPP', 'QQQQQQQ', 'QQQQQQQ', 'P#xxx#P', 'P#eee#P', 'P#xxx#P', 'PPPPPPP', 'PmPPPPP', 'P######', 'PPPPPPP', 'P######', 'PPPPPPP'), K=K, h=.75, ear=None, vents=False, top=riv(4, 4), sides=riv(4, 4), back=riv(4, 4))
    m.at('head'); m.box(-5.1, 5.1, 23.4, 24.7, -5.1, 5.1, 'sec', order=.7, decals={f: riv(6, 2) for f in 'fkrl'}); m.box(-1, 1, 32.6, 33.3, -4.9, 4.9, 'sec', order=.8, decals={'t': riv(2, 6)}); m.box(-1, 1, 24.7, 33.3, -5.25, -4.6, 'sec', order=.8, skip='f', decals={'k': riv(2, 6)})
    H.plate('r', -1.2, 1.2, 26.2, 29.2, 1.15, 'sec', decals={'r': riv(2, 3)}); H.plate('l', -1.2, 1.2, 26.2, 29.2, 1.15, 'sec', decals={'l': riv(2, 3)})
    chest = ('PPPPPPPPP', 'PmPPPPmPP', 'PPPPPPPPP', 'PPPPPPPDD', 'PPPPPPDDD', 'PmPPPDDDD', 'PPPPPDDDD', 'PPPPPDDDD', 'PPPPPDDDD', 'PPPPPDDDD', 'PmPPPPDDD', 'PPPPPPPDD', 'PPPPPPPPP', 'PmPPPPmPP', 'PPPPPPPPP', 'dssssssss', 'dsmssmsss', 'dssssssss', '#########', 'dssssssss', 'dsmssmsss', 'dssssssss', '#########', 'sssssssss', 'sssssssss')
    torso(m, chest, K=K, h=.7, back=riv(5, 6), belt='sec', belt_h=.95, buckle='brass', row=4)
    m.at('body')                                                 # fuel tanks and a motor on the back
    for s in (-1, 1): a, b = sorted((s * .5, s * 3.3)); m.box(a, b, 14.6, 22.6, -5.2, -2.6, 'tank', order=.8, skip='f', decals={'k': [('h', .2), ('h', .8)]}); m.box(min(s * 1.2, s * 2.6), max(s * 1.2, s * 2.6), 22.6, 23.6, -4.6, -3.2, 'brass', order=.85)
    m.box(-.5, .5, 13.6, 21, -4.4, -2.6, 'met', order=.75, skip='f', decals={'k': [('vent', 0, .1, 1, .9, 7)]}); B.plate('k', -3.6, 3.6, 13.4, 14.4, 1.4, 'sec', decals={'k': riv(6, 2)})
    s = m.mark(); limbs(m)
    A.wrap(20.2, 24.7, 1.05, 'pri', decals={f: riv(4, 3) for f in 'frkt'}); A.wrap(16.2, 19.2, .75, 'sec', decals={f: riv(3, 2) for f in 'frk'}); A.wrap(12.6, 16.6, 1.05, 'pri', bone='left_forearm', decals={f: riv(4, 3) for f in 'frk'}); A.wrap(11.5, 13, .6, 'sec', bone='left_forearm', mats={'b': 'dark'}, decals={'r': [('v', .25), ('v', .5), ('v', .75)]})
    A.plate('r', -1.4, 1.4, 20.6, 24.4, 1.5, 'sec', decals={'r': riv(2, 3)}); m.at('left_arm'); m.box(4.7, 8.4, 24.7, 25.5, -1.6, 1.6, 'sec', order=.85, decals={'t': riv(3, 3)})
    L.wrap(6.9, 11.6, .62, 'pri', decals={f: riv(3, 3) for f in 'frk'}); L.plate('f', .1, 3.7, 7.4, 11.2, 1.1, 'sec', decals={'f': riv(3, 3)}); L.plate('f', .4, 3.4, 5.1, 7.6, 1.45, 'met', bone='left_shin', decals={'f': riv(2, 2)}); L.wrap(1.9, 5.4, .85, 'pri', bone='left_shin', decals={f: riv(4, 3) for f in 'frk'})
    L.plate('k', .5, 1.7, 1.2, 6.2, 1.7, 'met', bone='calf_left', decals={'k': [('h', .3)]}); L.plate('k', 2.1, 3.3, 1.2, 6.2, 1.7, 'met', bone='calf_left', decals={'k': [('h', .3)]}); m.at('calf_left'); m.box(.6, 1.6, 1.12, 1.2, -3.6, -2.4, 'flame', order=.9, skip='t'); m.box(2.2, 3.2, 1.12, 1.2, -3.6, -2.4, 'flame', order=.9, skip='t')
    L.wrap(-.35, 2.2, .95, 'sec', bone='left_shin', front=.7, mats={'b': 'dark'}, decals={'f': riv(4, 2), 'r': riv(5, 2)}); done(m, s)
    m.at('right_forearm')                                        # flamethrower
    m.box(-10.4, -9., 11, 18.4, -1.1, 1.1, 'met', order=.9, decals={'l': [('vent', .15, .3, .85, .9, 5)]}); m.box(-10.1, -9.3, 10.3, 11, -.5, .5, 'brass', order=.95, decals={}); m.box(-9.95, -9.45, 10.2, 10.32, -.3, .3, 'flame', order=.97, skip='t'); m.box(-10.2, -9.2, 18.4, 19.4, -.5, .5, 'tank', order=.92)
    m.at('left_forearm'); m.box(9., 10.8, 12.4, 17.8, -1, 1, 'tank', order=.9, decals={'r': [('h', .2), ('h', .8)]}); m.box(9.3, 10.5, 11.6, 12.4, -.7, .7, 'dark', order=.95); m.box(9.6, 10.2, 11, 11.6, -.35, .35, 'brass', order=.97); return m


def mk_2():
    """Bare metal test suit: silver all over, rivet lines, dorsal air brakes."""
    m = start('mk_2', mats((186, 191, 198), (152, 157, 166), met=(112, 117, 126), dark=(52, 54, 60), gloss=.6, noise=.018)); K = key(); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', side='sec', K=key(p=.7), face=('cPPPPPP', 'PPPPPPP', 'PPPPPPP', 'PPPPPPP', 'QQQPPPP', 'QQQQQQP', 'dddQQQQ', '#eeeQQQ', 'P##eePQ', 'PPPPPPP', 'PPPPPPP', '#PPPPPP', 'c#P####', 'cc#PPPP'), sides=[('h', .72), ('v', .75), ('rivets', 2, 5, 4)])
    st = m.mark(); H.plate('r', 1.6, 4.5, 24., 26.2, .8, 'pri'); m.mirror(st)
    torso(m, ('PPPPPPPpp', 'PPPPPPPPp', 'QQQQQQQPP', 'QQQQQQQPP', 'QQQQQQQPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQQPP', '#QQQQQQQP', 's########', 'ss#PPPPPP', 'ss#PPPPPP', 'ss#######', 'ss#PPPPPP', 'ss#PPPPPP', 's########', 's#PPPPPPP', 's#PPPPPPP', '#########', 'sssssssss', 'sssssssss', 'sssssssss'), K=K, side='sec', back=[('h', .5), ('v', .5), ('rivets', 2, 5, 6)], belt='sec', row=5)
    s = m.mark(); B.plate('k', .5, 4, 17.8, 23.6, .95, 'pri', decals={'k': [('h', .5), ('rivets', 1, 3, 4)]}); B.plate('k', 1, 3.2, 14, 16.8, .85, 'met', decals={'k': [('vent', .1, .1, .9, .9, 4)]})
    m.at('flap_left'); m.box(1., 3.8, 18.6, 22.4, -3.35, -2.95, 'sec', order=.9, decals={'k': [('h', .3)]}); limbs(m)
    A.wrap(20.6, 24.5, .85, 'pri', decals={'r': [('h', .3), ('rivets', 1, 3, 3)]}); A.plate('r', -1.6, 1.6, 21.2, 24.2, 1.2, 'pri', decals={'r': [('h', .5)]}); A.wrap(18, 20.4, .45, 'sec', decals={'r': [('v', .5)]}); A.wrap(14, 17.8, .72, 'pri', bone='left_forearm', decals={'r': [('h', .7), ('rivets', 1, 3, 3)], 'f': [('v', .5)]}); A.plate('r', -1.1, 1.1, 14.5, 17.4, 1.05, 'sec', bone='left_forearm', decals={'r': [('vent', .15, .2, .85, .8, 3)]}); hand(m, 'sec', 'pri'); palm(m)
    L.wrap(7.4, 12, .46, 'pri', decals={'f': [('v', .5), ('rivets', 1, 3, 3)], 'r': [('h', .4)]}); L.plate('f', .4, 3.4, 8, 11.6, .8, 'pri', decals={'f': [('h', .35)]}); L.plate('r', -1.2, 1.2, 8.2, 11.4, .85, 'sec', decals={'r': [('vent', .2, .15, .8, .6, 3)]}); L.wrap(6, 7.2, .5, 'met'); L.plate('f', .7, 3.1, 5.6, 7.7, .98, 'sec', bone='left_shin')
    L.wrap(2.2, 5.8, .62, 'pri', bone='left_shin', decals={'f': [('v', .5)], 'r': [('h', .5), ('rivets', 1, 3, 3)]}); L.plate('k', .5, 3.3, 2.4, 5.4, 1.05, 'sec', bone='calf_left', decals={'k': [('h', .5)]}); boot(m, 'pri', 'sec'); sole(m); return done(m, s)


def mk_3():
    """Red with a gold mask, thighs and upper arms."""
    m = start('mk_3', mats((168, 22, 24), (226, 168, 58), gloss=.5)); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', K=key(p=.7), face=('cSSSSSS', 'SSSSSSS', 'SSSSSSS', 'SSSSSSS', 'TTSSSSS', 'TTTTTSS', 'dddTTTT', '#eeeTTT', 'S##eeST', 'SSSSSST', 'SSSSSSS', '#SSSSSS', 'c#SS###', 'ccSSSSS'), sides=[('h', .72), ('rect', .62, .0, 1, .34, 'sec')], ear='sec')
    st = m.mark(); H.plate('r', -3.8, .6, 30, 32.2, .78, 'pri'); m.mirror(st); H.plate('t', -1.2, 1.2, -3.6, 3.4, .8, 'pri', decals={'t': [('v', .5)]})
    torso(m, ('pPPPPPPpp', 'PPPPPPPPp', 'PQQQQQQPP', 'QQQQQQQPP', 'QQQQQQQPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQQPP', '#QQQQQQQP', 'S#QQQQQQQ', 'SS#######', 'SS#pppppp', 'SS#PPPPPP', 'SS#######', 'SS#pppppp', 'SS#PPPPPP', 'S########', 'S#PPPPPPP', '#PPPPPPPP', 'sssssssss', 'sssssssss', 'sssssssss'), side='sec', belt='sec', row=5)
    s = m.mark(); B.plate('k', .3, 4, 18.4, 23.8, 1., 'pri', decals={'k': [('h', .4)]}); B.plate('k', .3, 3, 13.6, 17.9, .8, 'sec', decals={'k': [('h', .5)]}); B.plate('k', 1.2, 3, 19.4, 21.6, 1.15, 'dark', decals={'k': [('vent', .1, .1, .9, .9, 3)]})
    m.at('flap_left'); m.box(1., 4., 19., 22.6, -3.55, -3.1, 'pri', order=.9, decals={'k': [('h', .25)]}); limbs(m)
    A.wrap(20.4, 24.5, .9, 'pri', decals={'r': [('h', .3)], 'f': [('h', .3)]}); A.plate('r', -1.7, 1.7, 21, 24.3, 1.28, 'pri'); A.plate('t', 4.8, 7.8, -1.5, 1.5, .82, 'sec'); A.wrap(17.8, 20.2, .45, 'sec', decals={'r': [('v', .5)]}); A.wrap(14.2, 17.6, .8, 'pri', bone='left_forearm', decals={'r': [('h', .75)], 'f': [('v', .5)]}); A.plate('r', -1.2, 1.2, 14.8, 17.2, 1.1, 'pri', bone='left_forearm', decals={'r': [('h', .5)]}); A.plate('f', 5, 7, 14.8, 17.2, 1.05, 'sec', bone='left_forearm'); hand(m, 'pri', 'sec'); palm(m)
    L.wrap(7.6, 12, .46, 'sec', decals={'f': [('v', .5)], 'k': [('h', .5)]}); L.plate('r', -1.5, 1.5, 7.8, 11.8, .85, 'pri', decals={'r': [('h', .3)]}); L.plate('f', .7, 3.1, 8.2, 11.4, .72, 'sec', decals={'f': [('h', .5)]}); L.wrap(6.2, 7.4, .5, 'dark'); L.plate('f', .5, 3.3, 5.8, 8, 1.05, 'pri', bone='left_shin', decals={'f': [('h', .5)]})
    L.wrap(2.2, 6, .66, 'pri', bone='left_shin', decals={'f': [('v', .5)], 'r': [('h', .7)]}); L.plate('f', 1.1, 2.7, 2.2, 5.6, 1., 'pri', bone='left_shin'); L.plate('k', .5, 3.3, 2.4, 5.6, 1.1, 'sec', bone='calf_left', decals={'k': [('h', .5)]}); boot(m, 'pri', 'sec'); sole(m); return done(m, s)


def mk_4():
    """Slimmer successor: smooth red chest, gold waist and forearms."""
    m = start('mk_4', mats((186, 18, 28), (236, 186, 76), met=(156, 160, 168), gloss=.65, noise=.018)); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', K=key(p=.68, step=.22), face=('ccSSSSS', 'cSSSSSS', 'SSSSSSS', 'SSSSSSS', 'SSSSSSS', 'TTTTSSS', 'ddTTTTT', '#eeTTTT', '##eeeST', 'SS####S', 'SSSSSSS', 'cSSSSSS', 'cSSS###', 'ccSSSSS'), sides=[('v', .62), ('rect', .8, .0, 1, .55, 'sec')], ear='pri')
    H.plate('t', -.6, .6, -4, 3.8, .75, 'pri')
    torso(m, ('SSPPPPPPP', 'PPPPPPPPP', 'PQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', '#QQQQQQPP', 'P#QQQQQQP', 'PP#QQQQQQ', 'PPP######', 'PPP#SSSSS', 'PPP#SSSSS', 'PP#ssssss', 'PP#SSSSSS', 'PP#SSSSSS', 'P#sssssss', 'P#SSSSSSS', '#SSSSSSSS', '#SSSSSSSS', 'ppppppppp', 'ppppppppp', 'ppppppppp'), belt='pri', belt_h=.64, buckle='sec', row=4, back=[('h', .62), ('h', .3), ('v', .5)])
    s = m.mark(); B.plate('k', .2, 3.6, 19, 23.8, .85, 'pri', decals={'k': [('h', .5)]}); B.plate('k', .2, 1.4, 13.4, 18.6, .85, 'sec', decals={'k': [('vent', 0, .05, 1, .95, 5)]}); m.at('flap_left'); m.box(1.2, 3.6, 19.6, 22.8, -3.4, -2.95, 'sec', order=.9); limbs(m)
    A.wrap(21, 24.5, .75, 'pri', decals={'r': [('h', .35)]}); A.plate('r', -1.4, 1.4, 21.6, 24.2, 1.05, 'sec'); A.wrap(18.6, 20.8, .42, 'pri', decals={'r': [('v', .5)]}); A.wrap(14, 18.4, .64, 'sec', bone='left_forearm', decals={'r': [('v', .35), ('v', .7)], 'f': [('h', .8)]}); A.plate('r', -1.8, -.2, 14.4, 18.2, .95, 'pri', bone='left_forearm'); A.plate('r', .5, 1.8, 14.4, 18.2, .95, 'pri', bone='left_forearm'); hand(m, 'pri', 'sec', h=.46); palm(m)
    L.wrap(7.4, 12, .44, 'pri', decals={'f': [('v', .5)], 'r': [('h', .6)]}); L.plate('f', .5, 1.8, 7.8, 11.6, .72, 'pri'); L.plate('f', 2.2, 3.5, 7.8, 11.6, .72, 'pri'); L.plate('r', -1, 1, 8, 11.8, .72, 'sec', decals={'r': [('h', .3), ('h', .7)]}); L.wrap(5.8, 7.2, .5, 'sec'); L.plate('f', .9, 2.9, 5.4, 7.8, .9, 'sec', bone='left_shin')
    L.wrap(2.2, 5.6, .56, 'sec', bone='left_shin', decals={'f': [('v', .5)], 'r': [('v', .5)]}); L.plate('f', .7, 3.1, 1.8, 5, .85, 'pri', bone='left_shin', decals={'f': [('h', .7)]}); L.plate('k', .7, 3.1, 2.4, 5.4, .95, 'pri', bone='calf_left', decals={'k': [('v', .5)]}); boot(m, 'pri', 'pri', h=.58, toe=.7); sole(m); return done(m, s)


def mk_5():
    """Folds into a case: red and silver strips over a dark mesh."""
    m = start('mk_5', mats((184, 24, 26), (200, 204, 210), dark=(44, 45, 51), gloss=.45, noise=.022)); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', side='pri', K=key(p=.66, step=.22), face=('cccSSSS', 'ccSSSSS', 'cSSSSSS', 'cSSSSSS', 'STTTSSS', 'STTTTTS', 'SdddTTT', 'S#eeTTT', 'S##eeST', 'cSSSSSS', 'cSSSSSS', 'cSSSSSS', 'cc#S###', 'ccc#SSS'), sides=[('rect', .0, .62, 1, .74, 'sec'), ('rect', .3, 0, .42, .6, 'sec')], ear='sec', top=[('v', .32), ('v', .66)])
    stripe = [('h', .125 * i) for i in range(1, 8)]
    torso(m, ('SSpppppSS', 'SSSpppSSS', 'pSSSpSSSp', 'ppSSSSSpp', 'QQpSSSppp', 'QQQpSSSpp', 'QQQQpSSSp', 'QQQQpSSSp', 'QQQpSSSpp', 'QQpSSSppp', 'ppSSSpppp', 'pSSSp####', 'SSSp#SSSS', 'SSp#SSSSS', 'Sp#######', 'pp#PPPPPP', 'pp#PPPPPP', 'pp#######', 'pp#SSSSSS', 'pp#SSSSSS', 'pp#######', 'p#PPPPPPP', 'sssssssss', 'sssssssss', 'sssssssss'), side='sec', belt='sec', belt_h=.7, buckle='pri', row=3, back=[('h', .5), ('v', .3), ('v', .68)])
    s = m.mark()
    for i in range(5): B.plate('k', .2, 3.9 - .25 * i, 22 - 2 * i, 23.6 - 2 * i, .85, 'sec' if i % 2 else 'pri')
    limbs(m)
    for i, (y, c) in enumerate(((23.1, 'pri'), (21.6, 'sec'), (20.1, 'pri'))): A.wrap(y, y + 1.3 + (.1 if i == 0 else 0), .8 - .1 * i, c)
    A.plate('r', -1.2, 1.2, 20.6, 24.2, 1.05, 'sec', decals={'r': [('h', .5)]}); A.wrap(18.6, 19.8, .42, 'dark', decals={'r': [('h', .5)]})
    for i in range(4): A.wrap(14.4 + i * 1.05, 15.25 + i * 1.05, .62, 'sec' if i % 2 else 'pri', bone='left_forearm')
    A.plate('r', -.8, .8, 14.4, 18.4, .92, 'pri', bone='left_forearm', decals={'r': [('v', .5)]}); hand(m, 'pri', 'sec', h=.44); palm(m)
    L.wrap(10.4, 12, .44, 'sec'); L.wrap(8.9, 10.2, .44, 'pri'); L.wrap(7.4, 8.7, .44, 'sec'); L.plate('f', .7, 3.1, 7.8, 11.4, .75, 'pri', decals={'f': [('h', .33), ('h', .66)]}); L.plate('r', -.9, .9, 7.6, 11.8, .75, 'sec', decals={'r': stripe}); L.wrap(6, 7.2, .48, 'dark'); L.plate('f', .6, 3.2, 5.5, 7.5, .92, 'pri', bone='left_shin')
    for i in range(3): L.wrap(2.2 + i * 1.2, 3.2 + i * 1.2, .56, 'pri' if i % 2 else 'sec', bone='left_shin')
    L.plate('f', 1, 2.8, 2.2, 5.3, .85, 'pri', bone='left_shin', decals={'f': [('v', .5)]}); L.plate('k', .8, 3, 2.4, 5.2, .9, 'sec', bone='calf_left', decals={'k': [('h', .33), ('h', .66)]}); boot(m, 'sec', 'pri', h=.56, toe=.65); sole(m); return done(m, s)


def mk_42():
    """Comes apart: mostly gold, every section with its own lit latch."""
    m = start('mk_42', mats((222, 178, 92), (146, 24, 28), met=(164, 158, 146), dark=(42, 40, 42), gloss=.42, wear=.035)); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'sec', side='sec', frame='sec', chin='sec', K=key(p=.7, c=('sec', .58)), face=('cPPPPPP', 'PPPPPPP', 'PPPPPPP', 'P#PPPPP', 'P#QQPPP', 'QQQQQQP', 'dddQQQQ', '#eeeQQQ', 'P##eePQ', 'PPPPPPP', 'PPPPPPP', '#PPPPPP', 'c#PP###', 'ccPPPPP'), sides=[('h', .72), ('rect', .7, .1, .94, .62, 'pri')], ear='met')
    H.plate('t', -1.4, 1.4, -4.2, 4, .85, 'sec', decals={'t': [('v', .5)]}); H.plate('k', -1.4, 1.4, 27.2, 32.4, .85, 'sec', decals={'k': [('v', .5)]})
    torso(m, ('SSSSSSSSS', 'SSSSSSSSS', 'TTTTTTSSS', 'TTTTTTSSS', 'TTTTTTSSS', 'TTTTTSSSS', 'TTTTTSSSS', 'TTTTTSSSS', '#TTTTSSSS', 'P#TTTTSSS', 'PP#TTTTTS', 'PPP#TTTTT', 'PPPP#####', 'PPPP#SSSS', 'PPP#SSSSS', 'PPP######', 'PPP#ppppp', 'PP#PPPPPP', 'PP#PPPPPP', 'P########', '#PPPPPPPP', '#PPPPPPPP', 'ppppppppp', 'ppppppppp', 'ppppppppp'), side='pri', belt='pri', buckle='sec', row=4, reactor=('.rrr', 'rggg', 'rgkk', 'rgkw', 'rgkw', 'rgkk', 'rggg', '.rrr'))
    s = m.mark(); B.plate('k', .3, 4.2, 18.6, 23.9, 1., 'pri', decals={'k': [('h', .5), ('v', .5)]}); B.plate('k', .3, 2.6, 13.6, 18, .82, 'sec', decals={'k': [('h', .33), ('h', .66)]}); B.plate('f', 3.4, 4.3, 22.4, 23.3, 1.35, 'met'); B.plate('f', 3.6, 4.1, 22.6, 23.1, 1.42, 'glow')
    m.at('flap_left'); m.box(1., 4.1, 18.8, 22.8, -3.6, -3.1, 'sec', order=.9, decals={'k': [('h', .3)]}); limbs(m)
    A.wrap(20.6, 24.5, .88, 'pri', decals={'r': [('h', .35)]}); A.plate('r', -1.9, 1.9, 22.2, 24.9, 1.35, 'pri', decals={'r': [('v', .5)]}); A.plate('r', -.5, .5, 20.9, 21.9, 1.2, 'met'); A.plate('r', -.25, .25, 21.15, 21.65, 1.26, 'glow'); A.wrap(18.2, 20.4, .42, 'dark', decals={'r': [('h', .33), ('h', .66)]}); A.plate('f', 4.8, 7.2, 18.4, 20.2, .72, 'pri'); A.wrap(14.2, 18, .74, 'pri', bone='left_forearm', decals={'r': [('h', .2)], 'f': [('v', .5)]}); A.plate('r', -.7, .7, 14.6, 18.6, 1.25, 'sec', bone='left_forearm'); A.plate('f', 5, 7, 14.8, 17.4, 1., 'sec', bone='left_forearm'); hand(m, 'sec', 'pri'); palm(m)
    L.wrap(7.4, 12, .46, 'pri', decals={'f': [('h', .5)], 'r': [('h', .5)]}); L.plate('f', .4, 3.4, 9.4, 11.7, .82, 'pri'); L.plate('r', -1.6, 1.6, 9, 11.8, .85, 'sec'); L.plate('r', -.5, .5, 7.6, 8.6, .9, 'met'); L.plate('r', -.25, .25, 7.85, 8.35, .96, 'glow'); L.wrap(6.2, 7.2, .5, 'dark'); L.plate('f', .5, 3.3, 5.6, 8.6, 1.08, 'sec', bone='left_shin', decals={'f': [('h', .35)]})
    L.wrap(2.2, 6, .66, 'pri', bone='left_shin', decals={'f': [('v', .5)], 'r': [('h', .6)]}); L.plate('r', -.45, .45, 3, 3.9, .95, 'met', bone='left_shin'); L.plate('r', -.2, .2, 3.25, 3.65, 1.01, 'glow', bone='left_shin'); L.plate('k', .5, 3.3, 2.4, 5.8, 1.12, 'pri', bone='calf_left', decals={'k': [('h', .4)]}); boot(m, 'sec', 'pri'); sole(m); return done(m, s)


def mk_43():
    """Red refinement of the 42: silver flanks, gold chevrons, shoulder pods."""
    m = start('mk_43', mats((152, 16, 22), (232, 180, 72), met=(182, 186, 194), dark=(36, 36, 42), gloss=.6, noise=.02)); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', K=key(p=.7), face=('ccSSSSS', 'cSSSSSS', 'SSSSSSS', 'SSSSSSS', 'STTSSSS', 'TTTTTSS', 'dddTTTT', '#eeeTTT', '###eeST', 'TSS###S', 'TSSSSSS', 'cTSSSSS', 'cTSS###', 'ccTSSSS'), sides=[('h', .72), ('rect', .66, .06, .9, .3, 'met')], ear='sec')
    H.plate('t', -.9, .9, -4.3, 4.2, .95, 'pri'); st = m.mark(); H.plate('r', -3.6, 1.2, 30.4, 31.8, .75, 'sec'); m.mirror(st)
    torso(m, ('PPPPPPPPP', 'QQQQQSSPP', 'QQQQSSPPP', 'QQQSSPPPP', 'QQQSSPPPP', 'QQQQSPPPP', 'QQQQSPPPP', 'QQQQSPPPP', 'QQQQSPPPP', 'QQQSSPPPP', '#QQSSSPPP', 'M##SSSSPP', 'MMM#QSSSS', 'MMM#QQQSS', 'MMM######', 'MM#MMMMMM', 'MM#MMMMMM', 'MM#######', 'MM#PPPPPP', 'M#PPPPPPP', 'M########', '#PPPPPPPP', 'ppppppppp', 'ppppppppp', 'ppppppppp'), side='met', belt='pri', buckle='sec', row=4)
    s = m.mark(); B.plate('k', .3, 4.2, 18.8, 23.9, 1.02, 'pri', decals={'k': [('h', .3)]}); B.plate('k', .3, 3, 14, 18.2, .85, 'met', decals={'k': [('vent', .1, .1, .9, .9, 5)]}); m.at('flap_left'); m.box(.9, 4., 19.2, 22.9, -3.55, -3.1, 'sec', order=.9); limbs(m)
    A.wrap(20.2, 24.5, .92, 'pri', decals={'r': [('h', .25)], 'f': [('h', .25)]}); A.plate('r', -1.8, 1.8, 20.8, 24.6, 1.3, 'pri', decals={'r': [('h', .5)]}); A.plate('r', -.6, .6, 21.6, 23.8, 1.46, 'sec'); m.at('left_arm'); m.box(5., 7.8, 24.5, 25.7, -1.8, 1.2, 'met', order=.9, decals={'t': [('v', .5)]}); m.box(5.3, 6.2, 24.75, 25.45, 1.2, 1.32, 'glow', order=.95, skip='k'); m.box(6.6, 7.5, 24.75, 25.45, 1.2, 1.32, 'glow', order=.95, skip='k')
    A.wrap(17.9, 20, .42, 'met', decals={'r': [('v', .5)], 'f': [('v', .5)]}); A.wrap(14, 17.7, .78, 'pri', bone='left_forearm', decals={'r': [('h', .8)], 'f': [('h', .8)]}); A.plate('r', -1.4, 1.4, 14.4, 16.6, 1.12, 'sec', bone='left_forearm', decals={'r': [('v', .5)]}); A.plate('f', 4.9, 7.1, 14.4, 17.2, 1.05, 'pri', bone='left_forearm', decals={'f': [('h', .5)]}); hand(m, 'pri', 'met'); palm(m)
    L.wrap(7.4, 12, .46, 'pri', decals={'f': [('v', .5)]}); L.plate('f', .4, 3.4, 8.2, 11.7, .84, 'pri', decals={'f': [('h', .3)]}); L.plate('r', -1.6, 1.6, 7.8, 11.8, .8, 'met', decals={'r': [('vent', .2, .1, .8, .5, 3)]}); L.wrap(6.1, 7.2, .5, 'met'); L.plate('f', .5, 3.3, 5.6, 7.9, 1.08, 'met', bone='left_shin', decals={'f': [('h', .5)]})
    L.wrap(2.2, 5.9, .68, 'pri', bone='left_shin', decals={'f': [('v', .5)], 'r': [('h', .4)]}); L.plate('f', .9, 2.9, 2.2, 5.2, 1.02, 'sec', bone='left_shin', decals={'f': [('v', .5)]}); L.plate('r', -1.2, 1.2, 3.2, 5.6, .98, 'pri', bone='left_shin'); L.plate('k', .5, 3.3, 2.4, 5.7, 1.18, 'sec', bone='calf_left', decals={'k': [('h', .3), ('h', .65)]}); boot(m, 'pri', 'met'); sole(m); return done(m, s)


def mk_44():
    """Mammoth: a walking wall. The pilot's own boxes sit deep inside huge square shoulders, fists and boots."""
    m = start('mk_44', mats((146, 22, 24), (216, 160, 62), met=(128, 132, 141), dark=(38, 38, 43), gloss=.35, wear=.03), elbow=16., knee=6.4)
    m.bones['flap_left'] = ((4.4, 23, -5.6), 'body'); m.bone('left_foot', (3.4, 1.6, 0), 'left_shin'); m.bone('cockpit', (0, 24, 0), 'body'); H, B, A, L = m.H, m.B, m.A, m.L; rv = lambda x=4, y=4: [('rivets', 1, x, y)]
    helmet(m, 'pri', K=key(p=.7, step=.3), face=('SSSSSSS', 'SSSSSSS', 'SSSSSSS', 'TTTSSSS', 'TTTTTTS', 'ddTTTTT', '#eeeTTT', 'S#eeeeT', 'SS###ST', 'SSSSSSS', 'SSSSSSS', 'cSSSSSS', 'c#S####', 'ccTTTTT'), sides=[('h', .72), ('vent', .55, .1, .9, .6, 4)], ear='met', frame='pri', chin='sec')
    H.plate('t', -2, 2, -4, 4, .95, 'pri', decals={'t': [('v', .5), *rv(3, 5)]})
    m.at('body')                                                 # torso block 17 wide, 11 deep
    m.box(-7.2, 7.2, 17.6, 25.4, -4.8, 4.2, 'pri', order=.2, skip='', mats={'b': 'dark'}, decals={'r': [('h', .5)], 'l': [('h', .5)], 't': rv(6, 4)}); m.box(-5.2, 5.2, 11.4, 17.6, -3.6, 3.6, 'met', order=.1, skip='t', decals={'r': [('h', .3), ('h', .65)], 'l': [('h', .3), ('h', .65)], 'k': [('h', .3), ('h', .65), ('v', .5)]})
    big = ('PPPPPPPPPPPPPPP', 'PQQQQQQQQQQQQQP', 'PQSQQQQQQQQSQQP', 'PQQQQQQQQQQQQPP', 'PQQQQQQQQQQPPPP', 'PQQQQQQQQQPPPPP', 'PQQQQQQQQQPPPPP', 'PQQQQQQQQQPPPPP', 'PQQQQQQQQQPPPPP', 'PQQQQQQQQQPPPPP', '#QQQQQQQQQPPPPP', 'S#QQQQQQQQQPPPP', 'SS#QSQQQQQQQSQQ', 'SSS#QQQQQQQQQQQ', '#SSS###########')
    m.relief('f', -7.5, 25.2, inset(big, ('..rrrr', '.rgggg', 'rggkkk', 'rgkkkw', 'rgkkww', 'rgkkww', 'rgkkkw', 'rggkkk', '.rgggg', '..rrrr'), 3), key(p=.2, step=.7), 4.2, along=.3, floor=0)
    for i, (w, c) in enumerate(((4.4, 'pri'), (4.0, 'sec'), (3.6, 'pri'))): m.at('body'); m.box(-w, w, 15.7 - i * 1.9, 17.3 - i * 1.9, 3.4, 5.1 - i * .35, c, order=.6 + .05 * i, skip='k', decals={'f': [('v', .33), ('v', .66), *rv(5, 2)]})
    m.box(-5.7, 5.7, 10.6, 12.4, -4.16, 4.16, 'sec', order=.55, decals={'f': rv(7, 2), 'k': rv(7, 2)}); m.box(-1.6, 1.6, 9.2, 12.2, -3.6, 4.7, 'pri', order=.7, decals={'f': [('h', .5)]})
    for s_ in (-1, 1): a, b = sorted((s_ * 5.2, s_ * 7.4)); m.box(a, b, 25.4, 28.6, -4.2, 3.2, 'pri', order=.75, decals={'f': rv(3, 3), 't': rv(3, 4)})
    m.box(-5.2, 5.2, 25.4, 28.2, -5., -4.7 + .05, 'met', order=.72, decals={'k': [('vent', .05, .1, .95, .9, 3)]}); m.box(-5.2, 5.2, 24.6, 25.9, 3.9, 5.2, 'sec', order=.74, decals={'f': rv(6, 2)})
    # the seat: a padded back, a headrest, lit rails. Only seen while the front is open; the pilot is 10.4 wide and 2.6 deep in here
    m.at('cockpit'); m.box(-5.3, 5.3, 10.2, 25, -4.3, -1.9, 'dark', order=.1, skip='k', decals={'f': [('h', .2), ('h', .4), ('h', .6), ('h', .8), ('v', .28), ('v', .72)]}); m.box(-2.6, 2.6, 25, 30.4, -4.3, -3., 'dark', order=.1, skip='k', decals={'f': [('h', .5)]})
    m.box(-1.2, 1.2, 12, 24, -1.92, -1.6, 'met', order=.1, skip='k', decals={'f': [('vent', .1, .05, .9, .95, 9)]})
    for s_ in (-1, 1):
        a, b = sorted((s_ * 5.6, s_ * 6.9)); m.box(a, b, 17.8, 25, -4.3, 2.4, 'met', order=.1, decals={'r': [('h', .5)], 'l': [('h', .5)], 'f': [('h', .33), ('h', .66)]}); a, b = sorted((s_ * 5.95, s_ * 6.5)); m.box(a, b, 18.6, 24.4, 2.4, 2.55, 'glow', order=.1, skip='k')
        a, b = sorted((s_ * 3.6, s_ * 4.1)); m.box(a, b, 11.4, 24, -1.92, -1.7, 'glow', order=.1, skip='k')
    s = m.mark(); m.at('body'); m.box(.4, 6.6, 15.2, 24.8, -6.6, -4.8, 'pri', order=.6, skip='f', decals={'k': [('h', .3), *rv(4, 5)]}); m.box(2.2, 5.4, 19.6, 22.8, -7.5, -6.6, 'met', order=.8, skip='f'); m.box(2.8, 4.8, 20.2, 22.2, -7.62, -7.5, 'glow', order=.9, skip='f'); m.box(2.4, 4.8, 15.8, 18.4, -7.3, -6.6, 'met', order=.8, skip='f'); m.box(2.9, 4.3, 16.4, 17.8, -7.42, -7.3, 'glow', order=.9, skip='f')
    m.at('flap_left'); m.box(5.6, 7.6, 18, 24.4, -6.3, -5.1, 'sec', order=.85, decals={'k': [('h', .3)]}); limbs(m)
    m.at('left_arm')                                             # arms: 7 wide, longer than the pilot's
    m.box(4.2, 11.6, 16.2, 20.4, -2.9, 2.9, 'sec', order=.35, decals={f: [('h', .5), *rv(4, 2)] for f in 'frk'}); m.box(6.9, 13.6, 19.4, 27.4, -4.6, 4.6, 'pri', order=.6, decals={'f': [('h', .3), *rv(4, 5)], 'k': [('h', .3), *rv(4, 5)], 'r': [('h', .3), *rv(5, 5)], 't': rv(4, 5)}); m.box(13.6, 14.5, 20.6, 26.2, -3, 3, 'sec', order=.85, skip='l', decals={'r': [('h', .5), *rv(3, 3)]}); m.box(8, 12.6, 27.4, 28.4, -3.4, 3.4, 'pri', order=.8, decals={'t': rv(3, 4)})
    m.at('left_forearm'); m.box(4.7, 11.2, 14.4, 16.6, -2.5, 2.5, 'met', order=.3, decals={f: [('h', .5)] for f in 'frk'}); m.box(4.4, 13, 7.6, 14.8, -4.1, 4.1, 'pri', order=.6, decals={'f': [('h', .75), *rv(4, 4)], 'k': [('h', .75), *rv(4, 4)], 'r': [('h', .75), *rv(4, 4)]}); m.box(13, 14.2, 8.4, 14, -2.6, 2.6, 'sec', order=.85, skip='l', decals={'r': [('vent', .15, .15, .85, .85, 5)]}); m.box(4.1, 13.3, 7, 8.4, -4.4, 4.4, 'sec', order=.75, decals={f: rv(5, 2) for f in 'frk'})
    m.box(5.2, 12.4, 3.4, 7.2, -3.4, 3.6, 'dark', order=.4, decals={'r': [('h', .5)]})
    for i in range(4): z = -3.5 + i * 1.8; m.box(9.6, 12.8, 2.6, 5.4, z, z + 1.6, 'met', order=.8); m.box(11.8, 13.2, 4.6, 6.8, z, z + 1.6, 'pri', order=.84)
    m.box(5., 6.8, 3, 6, 2.2, 4.4, 'met', order=.82); m.relief('b', 6.8, 2, ('.rrr', 'rggg', 'rgww', 'rgww', 'rgww', 'rgww', 'rggg', '.rrr'), {'r': ('met', .5), 'g': ('glow', .3), 'w': ('core', .3)}, 3.4, along=.7)
    m.at('left_leg'); m.box(.05, 5.8, 6.6, 12.6, -2.9, 2.9, 'met', order=.2); m.box(.05, 7, 7.6, 12.4, -3.4, 3.5, 'pri', order=.5, decals={'f': [('h', .4), *rv(4, 3)], 'r': [('h', .4), *rv(4, 3)], 'k': rv(4, 3)}); m.box(7, 7.8, 8.4, 11.8, -2, 2, 'sec', order=.8, skip='l', decals={'r': rv(3, 3)}); m.box(1., 5.6, 8.4, 11.6, 3.5, 4.3, 'pri', order=.75, skip='k', decals={'f': [('v', .5)]})
    m.at('left_shin'); m.box(.9, 6, 5.6, 8.4, 3, 4.9, 'sec', order=.8, decals={'f': rv(3, 2)}); m.box(.05, 7.2, 1.8, 6.8, -3.7, 3.7, 'pri', order=.55, decals={'f': [('h', .7), *rv(4, 3)], 'r': [('h', .7), *rv(4, 3)]}); m.box(1.2, 5.8, 2.4, 5.4, 3.7, 4.5, 'met', order=.8, skip='k', decals={'f': [('vent', .1, .15, .9, .85, 3)]}); m.box(1.2, 5.6, .9, 2.6, -2.4, 2.4, 'dark', order=.1); m.at('left_foot'); m.box(.03, 7.6, -.35, 2.2, -4.2, 5.2, 'sec', order=.65, mats={'b': 'dark'}, decals={'f': [('h', .5), *rv(5, 2)], 'r': rv(6, 2)}); m.box(.8, 6.6, -.35, 1.4, 5.2, 6.2, 'met', order=.85, skip='k', mats={'b': 'dark'}, decals={'f': [('v', .33), ('v', .66)]})
    m.at('calf_left'); m.box(1.2, 5.8, 2.3, 7, -5.2, -3.5, 'sec', order=.8, skip='f', decals={'k': [('h', .3), ('h', .65)]}); m.at('left_foot'); m.relief('b', 1.5, 2, ('.rrr', 'rggg', 'rgww', 'rgww', 'rgww', 'rgww', 'rggg', '.rrr'), {'r': ('met', .55), 'g': ('glow', .48), 'w': ('core', .48)}, 0, along=.7); return done(m, s)


def mk_50():
    """Nanotech: one continuous skin with dark flow lines; almost flush with the body."""
    m = start('mk_50', mats((164, 16, 28), (220, 166, 72), met=(104, 110, 126), dark=(56, 60, 72), under=(34, 36, 44), gloss=.55, noise=.012), nano=True); K = key(p=.55, step=.16); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', K=key(p=.62, step=.17), face=('ccSSSSS', 'cSSSSSS', 'cSSSSSS', 'SSSSSSS', 'SSSSSSS', 'STTTSSS', 'dddTTTT', '#eeeTTT', 'S##eeeT', 'SSS###S', 'SSSSSSS', 'cSSSSSS', 'ccSSS##', 'cccSSSS'), h=.45, sides=[('rect', .42, .0, .5, .74, 'met'), ('rect', .42, .7, .95, .78, 'met')], ear=None, vents=False, back=[('v', .32), ('v', .66)])
    torso(m, ('pppppppmm', 'PPPPPPPPm', 'PPPPPPPPm', 'PQQQQPPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'QQQQQQPPP', 'PQQQQQPPP', 'mPQQQQQPP', 'mmPPQQQQP', 'pmmPPPPPP', 'ppmmmPPPP', 'pppPmmmmm', 'ppPPPmPPP', 'pPPPPmPPP', 'pPPPmmPPP', 'pPPPmPPPP', 'ppPPmPPPP', 'ppPmmPPPP', 'pppmPPPPP', 'ppmmPPPPP', 'pmmpppppp', 'mmppppppp', 'ppppppppp', 'ppppppppp'), K=K, h=.45, belt=None, reactor=TRI, row=3, back=[('v', .3), ('v', .68), ('h', .66)])
    B.plate('f', -1.6, 1.6, 11.5, 12.6, .75, 'sec'); s = m.mark(); B.plate('k', .3, 3.8, 18.6, 23.6, .8, 'pri', decals={'k': [('rect', .1, .1, .3, .9, 'met')]}); m.at('flap_left'); m.box(.9, 3.6, 18.8, 23, -3.1, -2.85, 'pri', order=.9); limbs(m)
    A.wrap(19.8, 24.45, .62, 'pri', decals={'r': [('rect', .0, .1, 1, .2, 'met')], 'f': [('rect', .0, .1, 1, .2, 'met')]}); A.plate('r', -1.5, 1.5, 21.4, 24, .85, 'pri'); A.wrap(17.4, 19.8, .45, 'pri', decals={'r': [('rect', .4, 0, .6, 1, 'met')]}); A.wrap(13.8, 17.4, .58, 'pri', bone='left_forearm', decals={'r': [('rect', .4, 0, .6, .8, 'met')], 'f': [('rect', .4, .2, .6, 1, 'met')]}); A.plate('r', -1.8, -.8, 14.2, 17.6, .78, 'pri', bone='left_forearm'); A.plate('r', .8, 1.8, 14.2, 17.6, .78, 'pri', bone='left_forearm'); hand(m, 'pri', 'sec', h=.46, y=13.8); palm(m)
    L.wrap(6.6, 12, .45, 'pri', decals={'r': [('rect', .4, 0, .6, 1, 'met')], 'f': [('rect', .0, .0, .16, .8, 'met'), ('rect', .84, .0, 1, .8, 'met')]}); L.plate('f', .8, 3, 7.6, 11.6, .66, 'pri'); L.wrap(5.8, 6.6, .4, 'met'); L.plate('f', .7, 3.1, 5.2, 7.2, .8, 'sec', bone='left_shin'); L.wrap(2, 5.8, .54, 'pri', bone='left_shin', decals={'r': [('rect', .4, 0, .6, 1, 'met')]}); L.plate('f', 1.1, 2.7, 1.8, 5, .74, 'pri', bone='left_shin'); L.plate('k', .8, 3, 2.4, 5.4, .8, 'met', bone='calf_left'); boot(m, 'pri', 'pri', h=.54, toe=.6, top=2); sole(m); return done(m, s)


def mk_85():
    """The flagship: gold arms and thighs, heavy red chest wings, lit nodes everywhere."""
    m = start('mk_85', mats((158, 14, 20), (230, 178, 80), met=(174, 178, 188), dark=(44, 44, 52), under=(36, 34, 40), gloss=.55, noise=.014), nano=True); K = key(p=.6, step=.24); H, B, A, L = m.H, m.B, m.A, m.L
    helmet(m, 'pri', side='pri', K=key(p=.66, step=.22), face=('cSSSSSS', 'SSSSSSS', 'SS#SSSS', 'SS#STTS', 'SSTTTTS', 'TTTTTTT', 'ddddTTT', '#eeeTTT', '###eeeT', 'SS###SS', 'SSSSSSS', '#SSSSSS', 'c#SS###', 'ccSSSSS'), sides=[('rect', .72, .0, 1, .62, 'sec'), ('h', .72)], ear='sec')
    H.plate('t', -.75, .75, -4.4, 4.2, .85, 'sec'); H.plate('k', -.75, .75, 27.4, 32.4, .8, 'sec')
    torso(m, ('SSSSPPPPP', 'SSPPPPPPP', 'SPPQQQQPP', 'PQQQQQQPP', 'QQQQQQQPP', 'QQQlQQQPP', 'QQQQQQQPP', 'QQQQQQQQP', '#QQQQQQQP', 'S#QQQQQQQ', 'SS#QQQQQQ', 'SSS#lQQQQ', 'SSSS#####', 'SSSS#PPPP', 'SSS#SSSSS', 'SSS#SSSSS', 'SSS######', 'SS#PPPPPP', 'SS#PPPPPP', 'S#SSSSSSS', '##SSSSSSS', 'PP#######', 'PPPpppppp', 'ppppppppp', 'ppppppppp'), K=K, side='sec', belt='sec', belt_h=.68, buckle='pri', reactor=TRI, row=3)
    s = m.mark(); B.plate('k', .3, 4.2, 18.6, 23.9, .95, 'pri', decals={'k': [('h', .3)]}); B.plate('k', .3, 2.4, 13.4, 18.2, .8, 'sec', decals={'k': [('h', .33), ('h', .66)]}); B.plate('k', 2.8, 3.6, 20.4, 21.2, 1.05, 'glow'); m.at('flap_left'); m.box(.9, 4.1, 18.9, 23.2, -3.5, -3.05, 'sec', order=.9); limbs(m)
    A.wrap(20.4, 24.5, .84, 'sec', decals={'r': [('h', .25)]}); A.plate('r', -1.9, 1.9, 21.8, 24.9, 1.25, 'pri', decals={'r': [('h', .4)]}); A.plate('t', 4.7, 8.2, -1.9, 1.9, .95, 'pri'); A.wrap(17.9, 20.2, .44, 'sec', decals={'r': [('v', .5)], 'f': [('v', .5)]}); A.plate('r', -.4, .4, 20.7, 21.5, .98, 'glow'); A.wrap(14, 17.7, .72, 'sec', bone='left_forearm', decals={'r': [('h', .75)], 'f': [('h', .75)]}); A.plate('r', -1.9, -.7, 14.3, 18.2, 1.08, 'pri', bone='left_forearm'); A.plate('r', .7, 1.9, 14.3, 18.2, 1.08, 'pri', bone='left_forearm'); A.plate('r', -.4, .4, 15.4, 16.2, .82, 'glow', bone='left_forearm'); A.plate('f', 5, 7, 14.4, 17, .98, 'pri', bone='left_forearm'); hand(m, 'pri', 'sec'); palm(m)
    L.wrap(7.4, 12, .46, 'sec', decals={'f': [('v', .5)], 'r': [('h', .4)]}); L.plate('f', .5, 1.8, 8, 11.7, .8, 'sec'); L.plate('f', 2.2, 3.5, 8, 11.7, .8, 'sec'); L.plate('r', -1.5, 1.5, 8.4, 11.8, .84, 'pri', decals={'r': [('h', .5)]}); L.wrap(6.1, 7.2, .5, 'dark'); L.plate('f', .6, 3.2, 5.6, 8, 1.02, 'pri', bone='left_shin', decals={'f': [('h', .5)]}); L.plate('f', 1.6, 2.2, 6.2, 6.8, 1.08, 'glow', bone='left_shin')
    L.wrap(2.2, 5.9, .64, 'pri', bone='left_shin', decals={'f': [('v', .5)], 'r': [('h', .7)]}); L.plate('f', 1, 2.8, 2.1, 5.3, .94, 'sec', bone='left_shin', decals={'f': [('h', .6)]}); L.plate('r', -1, 1, 2.6, 5.4, .9, 'sec', bone='left_shin'); L.plate('k', .5, 3.3, 2.4, 5.6, 1.05, 'sec', bone='calf_left', decals={'k': [('v', .5)]}); boot(m, 'pri', 'sec'); sole(m); return done(m, s)


def finished(make):
    def build():
        m = make(); m.shells(m.axis); return m
    return build


def mk_100():
    import liquid_suit
    return liquid_suit.mk_100(Mesh, Part, HEAD, BODY, ARM, LEG, palm, sole)


SUITS = {k: finished(v) for k, v in dict(mk_1=mk_1, mk_2=mk_2, mk_3=mk_3, mk_4=mk_4, mk_5=mk_5, mk_42=mk_42, mk_43=mk_43, mk_44=mk_44, mk_50=mk_50, mk_85=mk_85).items()}
SUITS['mk_100'] = mk_100                                       # liquid: it has no shells that open like doors
