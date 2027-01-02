"""MK 100: no plates on a frame but one liquid metal that has taken the shape of armour. Bright chrome, black gaps in which the
under-layer shows, wide round lights. Its surface is bent: every corner of a face gets a normal of its own, so that the sky runs
over it as it does over mercury, while the outline stays as square as that of everybody else here.

The whole hood belongs to the mask: with an open mask the metal has run back into a band around the forehead, two discs over the
ears and a piece on the chin, and hair and face of the wearer can be seen.
"""
import numpy as np
from meshlib import Mat, F_BASE, F_EMISSIVE

CHROME = .99                # this gloss and more: a mirror, see entity.fsh
HOOD = .53                  # the lining of the hood clears the second skin layer as well


def paint():
    k = dict(noise=.006, brush=.004, hi=.10, lo=.16, grad=.02, gloss=CHROME)
    return dict(pri=Mat((206, 210, 228), **k), sec=Mat((232, 235, 246), **k), met=Mat((118, 122, 146), **{**k, 'gloss': .9}), dark=Mat((24, 25, 34), noise=.02, brush=.01, hi=.2, lo=.2, gloss=.62),
                under=Mat((17, 18, 26), noise=.03, brush=.02, hi=.2, lo=.2, gloss=.6, grad=.02), glow=Mat((96, 226, 255), glow=True), core=Mat((236, 253, 255), glow=True), eye=Mat((206, 248, 255), glow=True), rin=Mat((30, 120, 150), glow=True))


def levels(p=.44, step=.11):
    """digits: silver, higher and higher; '.': the under-layer shows; m: a dark line; r: rim of a light; g, w: light.
    Two digits share one real height, the difference is only in the normals: smoother, and half as many faces"""
    k = {str(i + 1): ('pri', p + step * (i // 2 * 2 + .5), p + step * i) for i in range(7)}
    k.update(m=('met', p - .06), d=('dark', p - .04), r=('sec', p + step * 4.2), g=('glow', p + step * 3.3), w=('core', p + step * 3.3), e=('eye', p + step * 1.2), o=('glow', p - .05), q=('core', p - .05))
    return k


FRONT = (
    '122233332',
    '233444443',
    '345555554',
    '345555555',
    '355555555',
    '355555555',
    '355555555',
    '355555555',
    '345555555',
    '234555553',
    '.2355553.',
    '..233332.',
    'oo...22.3',
    '.ooo..333',
    '...o34443',
    'oo..34443',
    '.ooo22222',
    '...o34443',
    '1...34443',
    '12...2222',
    '123..3443',
    '23432.333',
    '344443.22',
    '3444444.3',
    '233333333')
BACK = (
    '122223333',
    '233333333',
    '344444432',
    '34555543.',
    '34555553.',
    '24555553q',
    '23455553o',
    '.2345552.',
    '..234431q',
    '...23221o',
    'oo...211.',
    '.ooo.322q',
    '...o.332o',
    '.....221.',
    '.....322q',
    '1....332o',
    '12...221.',
    '123...22.',
    '2343..332',
    '34443..33',
    '444443.22',
    '344444433',
    '233333333')
SIDE = (                                                                           # towards the front on the left of the map
    '2222222222',
    '3333333333',
    '2333333332',
    '..222222..',
    '..........',
    '...1221...',
    '..........',
    '...1221...',
    '..........',
    '...1221...',
    '..........',
    '....11....',
    '...1221...',
    '..122221..',
    '.12333321.',
    '1233333321',
    '2344444432',
    '3344444433',
    '2333333332')


def soften(m, start, axis, round_=.55, deep=3.4):
    """Bends the normals: around the axis of the limb, and where the height of the map changes, smoothly over two cells."""
    for q in m.quads[start:]:
        if q['flags'] & (F_BASE | F_EMISSIVE): continue
        n = q['n'][0].copy(); cx = axis.get(q['bone'], 0.); out = []
        for v in q['v']:
            a = n.copy(); w = 4.2 if abs(cx) < .1 else 2.2
            if abs(n[1]) < .9: a = a + round_ * np.array([(v[0] - cx) / w, 0, v[2] / 2.4]) * (1 - np.abs(n))
            else: a = a + .35 * np.array([(v[0] - cx) / w, 0, v[2] / 2.4])
            f = q.get('field')
            if f is not None:
                F = m.fields[f]; u, h = float(v @ F['UX']), float(v @ F['VX']); c, r = (u - F['left']) / F['cell'], (F['top'] - h) / F['cell']
                a = a - deep * (F['gx'](r, c) * F['UX'] - F['gy'](r, c) * F['VX'])
            out.append(a / np.linalg.norm(a))
        q['n'] = np.array(out)


def light(w, h, k=2.1):
    """an oval light in cells of a quarter of a unit, seen from outside: a silver rim, colour, a white core"""
    rows = []; a = min(w, h) / 2
    for r in range(h):
        s = ''
        for c in range(w):
            x, y = abs(c + .5 - w / 2) / (w / 2), abs(r + .5 - h / 2) / (h / 2); d = (1 - (x ** k + y ** k) ** (1 / k)) * a        # roughly how many cells it is to the rim
            s += '.' if d < -.10 else 'r' if d < .95 else 'g' if d < 2.0 else 'w'
        rows.append(s)
    return tuple(rows)


def lamp(m, face, bone, base, x, y, w, h, out, mirror=False):
    """sits on the plates: its middle, its size in units, how far its rim stands out from the body"""
    c, d = round(w * 4), round(h * 4); m.at(bone)
    m.relief(face, x - c / 8, y + d / 8, light(c, d), dict(r=('sec', out), g=('glow', out - .07), w=('core', out - .05)), base, cell=.25, mirror=False, floor=out - .30, along=.5)


def stamp(rows, art, r0, c0):
    rows = [list(r) for r in rows]
    for i, a in enumerate(art):
        for j, ch in enumerate(a):
            if ch != '.' and 0 <= r0 + i < len(rows) and 0 <= c0 + j < len(rows[0]): rows[r0 + i][c0 + j] = ch
    return tuple(''.join(r) for r in rows)


CORNER = .47


def band(part, top, faces, K, bone=None):
    """maps for the sides of a limb, eight cells wide. Front and back go on around the corner, so that no gap is left there; the sides end at it."""
    x0, x1, _, _, z0, z1 = part.b; K = {**K, '/': ('pri', CORNER, .36), '|': ('glow', CORNER)}; leg = part.inner is not None
    edge = lambda ch: '.' if ch == '.' else '|' if ch in 'ogw' else '/'
    for f, rows in faces.items():
        mid = (x0 + x1) / 2; left = {'f': mid - 2, 'k': -mid - 2, 'r': -2, 'l': -2}[f]; a, b = (f == 'k' or not leg, f == 'f' or not leg) if f in 'fk' else (False, False)
        part.art(f, left - .5 * a, top, tuple(edge(r[0]) * a + r + edge(r[-1]) * b for r in rows), K, bone=bone, mirror=False, along=.3, floor=.02 if a or b else .3)


def lid(m, bone, x0, x1, y, z, sign, mat='pri', order=.3, steps=((0, .0),)):
    m.at(bone)
    for inset, h in steps:
        a, b = sorted((y, y + sign * (h + .02))); m.box(x0 + inset, x1 - inset, a, b, -z + inset, z - inset, mat, skip='b' if sign > 0 else 't', order=order)


def mk_100(Mesh, Part, HEAD, BODY, ARM, LEG, palm, sole):
    m = Mesh('mk_100', paint(), density=2); m.nano = True; m.least = .07; K = levels()
    m.bone('head', (0, 24, 0)); m.bone('faceplate', (0, 28.2, 0), 'head'); m.bone('body', (0, 24, 0)); m.bone('flap_left', (2.4, 22.4, -2.7), 'body')
    m.bone('left_arm', (5, 22, 0)); m.bone('left_forearm', (6, 17.5, 0), 'left_arm'); m.bone('left_leg', (1.9, 12, 0)); m.bone('left_shin', (1.9, 6, 0), 'left_leg')
    H, B, A, L = Part(m, 'head', HEAD), Part(m, 'body', BODY), Part(m, 'left_arm', ARM), Part(m, 'left_leg', LEG, inner=.02); c = 2.2; m.H, m.B, m.A, m.L = H, B, A, L
    plain = {f: [] for f in 'fkrltb'}

    # ------------------------------------------------ hood and mask, all of it on the bone of the mask
    st = m.mark(); m.at('faceplate'); m.box(-4 - HOOD, 4 + HOOD, 23.7, 32 + HOOD, -4 - HOOD, 4 + HOOD, 'under', decals=plain, order=0); m.split(st, c)
    for q in m.quads[st:]: q['flags'] |= F_BASE; q['wipe'] = .5
    KH = levels(HOOD + .09, .085); KH['m'] = ('dark', HOOD + .05)
    mask = ('1122333333',
            '1234444444',
            '1234444455',
            '1234444455',
            '1234444455',
            '1344444444',
            '1344444443',
            '1344444332',
            '133mmm3332',
            '13mmmmmm32',
            '134mmmmmm3',
            '13444mmm34',
            '1234444455',
            '1234444455',
            '..33444444',
            '...3344444',
            '...1233mmm',
            '....122333')
    H.art('f', -5., 32.7, mask, KH, bone='faceplate', floor=HOOD, along=.5)
    slit = ('ee..........', 'eeeee.......', '.eeeeeeee...', '..eeeeeeeee.', '.....eeeeee.')                     # the eyes, in fine cells
    m.at('faceplate'); m.relief('f', -3.6, 28.45, tuple(x + '..' for x in slit), dict(e=('eye', HOOD + .16)), 4, cell=.25, floor=HOOD + .04, along=.5)
    crown = ('122222222222222221',) * 2 + ('233333333333333332',) * 3 + ('234444444444444432',) * 10 + ('233333333333333332',) * 2 + ('122222222222222221',)
    sides = ('223333333333333322', '223444444444444322', '223444444444444322', '223444444444444322', '223444444444444322', '223444444444444322', '223344444444443322', '222333333333333222', '112222222222222222', '..1222222222222211', '...122222222222211', '...m12222222222211', '..m..1222222222211', 'mm....122222222211', '.......12222222211', '........1222222211', '.........222222211')
    for f, rows in dict(t=crown, r=sides, l=tuple(r[::-1] for r in sides), k=tuple(r[0].replace('m', '.') + r for r in ('123333333',) + ('234444444',) * 8 + ('233333333', '122222222', '.12222222', '..1222222', '...122222', '....12222', '.....1222', '......122'))).items():
        m.at('faceplate'); m.relief(f, {'t': -4.5, 'r': -4.5, 'l': -4.5, 'k': -5.}[f], {'t': 4.5, 'r': 32.5, 'l': 32.5, 'k': 32.5}[f], rows, KH, {'t': 32, 'r': 4, 'l': -4, 'k': -4}[f], floor=HOOD, along=.5, mirror=f == 'k')

    # ------------------------------------------------ what stays of it with an open mask
    KB = levels(HOOD + .27, .05); m.at('head'); st = m.mark()
    brow = ('11112233', '22223333', '12222333', '......23', '.......2')                                  # comes to a point between the eyes
    brow = stamp(brow, ('.g', 'gw', 'gw', '.g'), 0, 6)
    m.relief('f', -4.5, 30.7, tuple('.' + b for b in brow), KB, 4, floor=.04, along=.9)
    for f, lft in (('r', -4.5), ('l', -4.5), ('k', -4.5)): m.at('head'); m.relief(f, lft, 30.7, ('1' * 18, '2' * 18, '1' * 18), KB, {'r': 4, 'l': -4, 'k': -4}[f], floor=.04, along=.9, mirror=False)
    for f in 'rl': lamp(m, f, 'head', 4 if f == 'r' else -4, -.4 if f == 'r' else .4, 28.3, 3.0, 3.0, HOOD + .62)
    for f in 'rl':
        rows = ('....22....', '....222...', '.....222..', '......2222', '.......222', '........22'); m.at('head')
        m.relief(f, -2.6 if f == 'l' else -2.4, 26.6, rows if f == 'l' else tuple(r[::-1] for r in rows), KB, 4 if f == 'r' else -4, floor=.04, along=.9, mirror=False)
    m.at('head'); chin = ('1.......', '11......', '.11.....', '.121....', '..122.33', '...123rr', '....3rgg', '.....rgg')      # from the ears down to the chin
    m.relief('f', -4.5, 27.2, tuple(r[0] + r for r in chin), {**KB, 'r': ('sec', HOOD + .5), 'g': ('glow', HOOD + .42)}, 4, floor=.04, along=.95)
    m.at('head'); m.relief('k', -3.5, 26.4, ('1222222', '2333333', '233333m', '233333m', '1222222'), KB, -4, floor=.04, along=.9)

    # ------------------------------------------------ chest, back, hips
    st = m.mark(); B.under(wipe=lambda p: abs(p[1] - 19.5) / 7.5, cell=c, dec=plain)
    top = 24.45
    KT = levels(.44, .12)
    lamp(m, 'f', 'body', 2, 0, 21.5, 5.0, 3.0, 1.22)                                      # the reactor: wide, as in no other suit
    B.art('f', -4.5, top, FRONT, KT, floor=.3, along=.3)
    B.art('k', -4.5, top, BACK, KT, floor=.3, along=.3)
    for f in 'rl': B.art(f, -2.5, top - .5, SIDE, levels(.40, .07), mirror=False, floor=.3, along=.25)
    m.at('body'); m.box(-4.4, 4.4, 24.28, 24.5, -2.5, 2.5, 'pri', skip='b', order=.3, decals=plain)
    KN = levels(.44, .1)
    # buckle and the lights at the hips
    B.art('f', -1., 13.7, ('.r', 'rg', 'rg', '.r'), {**KN, 'r': ('sec', 1.06), 'g': ('glow', .98)}, along=.8)
    s = m.mark()
    blade = ('.1222', '12333', '23443', '23443', '23443', '23443', '.2343', '..233', '...22')                 # shoulder blades that lift as air brakes
    m.at('flap_left'); m.relief('k', -4.3, 23.4, blade, levels(1.02, .08), -2, mirror=False, floor=.85, along=.9)

    # ------------------------------------------------ arm: shoulder, black upper arm with a silver muscle, gauntlet
    A.under(cell=c, dec=plain); L.under(wipe=lambda p: p[1] / 12, cell=c, dec=plain)
    for q in m.quads[s:]:
        if not q['flags'] & F_BASE: continue
        low = 'left_forearm' if q['bone'] == 'left_arm' else 'left_shin'
        if q['v'].mean(0)[1] < m.bones[low][0][1]: q['bone'] = low
    st2 = m.mark(); m.at('left_arm'); m.box(4.08, 7.92, 15.7, 19.3, -1.92, 1.92, 'under', order=0); m.at('left_leg'); m.box(.04, 3.82, 4.2, 7.8, -1.9, 1.9, 'under', order=0)
    for q in m.quads[st2:]: q['flags'] |= F_BASE; q['wipe'] = .5
    KS = levels(.52, .11); KS.update(r=('sec', 1.05), g=('glow', .96), w=('core', .96))
    KS['/'] = ('pri', CORNER, .36)
    cap = ('/33333333/', '/44444444/', '/55555555/', '/55555555/', '/55555555/', '/55555555/', '/44444444/', '/44444444/', './333333/.', '../2222/..')
    A.art('f', 3.5, 24.6, cap, KS, mirror=False, along=.4, floor=.02); A.art('r', -2., 24.6, tuple(r[1:-1] for r in cap), KS, mirror=False, along=.4)
    lamp(m, 'f', 'left_arm', 2, 6.35, 22.35, 2.5, 2.5, 1.14); lamp(m, 'r', 'left_arm', 8, 0, 22.35, 2.5, 2.5, 1.14)
    A.art('k', -8.5, 24.6, cap, KS, mirror=False, along=.4, floor=.02)
    A.art('l', -2.5, 24.6, ('2222222222',) * 3, levels(.40, .05), mirror=False, along=.3)
    m.at('left_arm'); m.box(3.62, 8.5, 24.35, 24.72, -2.5, 2.5, 'pri', skip='b', order=.5, decals=plain); m.box(5.2, 8.3, 24.72, 24.98, -2.0, 2.0, 'pri', skip='b', order=.55, decals=plain)
    KA = levels(.42, .10)
    band(A, 19.5, dict(f=('..233322', '..344432', '..344432', '...2332.'), r=('.233332.', '23444432', '23444432', '.233332.'), k=('22333...', '23444...', '23444...', '.2332...')), KA)
    KF = levels(.50, .11); KF.update(r=('sec', .98), g=('glow', .9), w=('core', .9), o=('glow', .46))
    f_arm = ('22333332', '23444443', '23444443', '23444443', '.2344432', '.2333332', 'oooooooo', '23333332')
    g_out = ('.233332.', '23444432', '23444432', '23444432', '23444432', '.234432.', 'oooooooo', '23333332'); lamp(m, 'r', 'left_forearm', 8, 0, 16.55, 1.75, 2.5, 1.02)
    for f, rows in dict(f=f_arm, r=tuple(g_out), k=tuple(r[::-1] for r in f_arm), l=('..2222..', '.233332.', '.233332.', '.233332.', '..2332..', '..2222..', 'oooooooo', '22222222')).items():
        band(A, 17.9, {f: rows}, KF if f != 'l' else {**levels(.42, .06), 'o': ('glow', .40)}, bone='left_forearm')
    KG = levels(.44, .1); KG['m'] = ('met', .36)
    fist = ('23333332', '34444443', '3m44m443', '3m44m443', '3m33m332')
    for f in 'frkl': band(A, 13.8, {f: fist if f != 'l' else ('22222222',) * 5}, KG if f != 'l' else levels(.41, .05), bone='left_forearm')
    m.at('left_forearm'); m.box(3.66, 8.34, 11.4, 11.62, -2.37, 2.37, 'dark', skip='t', order=.3, decals=plain); palm(m, ring='sec')

    # ------------------------------------------------ leg: hip light, a line of light down the outside, black inside
    KL = levels(.44, .10); KL.update(r=('sec', 1.0), g=('glow', .9), w=('core', .9), o=('glow', .50), q=('core', .50))
    lamp(m, 'r', 'left_leg', 3.9, 0, 10.35, 2.25, 3.0, 1.02)
    t_f = ('.3444443', '.3455543', '.3455543', '.3455543', '.3455543', '.3455543', '.2455543', '..345543', '..345543', '..234432', '...23322', '....2222')
    t_r = ('34444443', '34444443', '34444443', '34444443', '34444443', '34444443', '34444443', '344oo443', '344oo443', '234oo432', '.23oo32.', '..2oo2..')
    t_k = ('3444443.', '3455543.', '3455543.', '3455543.', '3455543.', '3455543.', '345543..', '345543..', '234432..', '.23322..', '........', '........')
    for f, rows in dict(f=t_f, r=t_r, k=t_k).items(): band(L, 12.1, {f: rows}, KL)
    L.art('l', -1., 11.6, ('1111',) * 6, levels(.34, .03), mirror=False, along=.2)
    KP = levels(.50, .12); KP['o'] = ('glow', .56)
    band(L, 6.9, dict(f=('..3553..', '.355553.', '.355553.', '..3553..')), {**KP, **{str(i): ('pri', .5 + .12 * i) for i in range(1, 7)}}, bone='left_shin')
    s_f = ('..2332..', '.234432.', '.345543.', '.345543.', '.345543.', '.234432.', '..2332..')
    s_r = ('..2oo2..', '.23oo32.', '234oo432', '234oo432', '234oo432', '.23oo32.', '..2oo2..')
    s_k = ('..2222..', '.234432.', '23455432', '23455432', '23455432', '.234432.', '..2332..')
    for f, rows in dict(f=s_f, r=s_r, k=s_k).items(): band(L, 5.5, {f: rows}, KL, bone='left_shin')
    KB2 = levels(.56, .10); KB2['o'] = ('glow', .50)
    boot_f = ('.2oooo2.', '34444443', '45555554', '45555554', '34444443'); boot_r = ('oooooooo', '34444443', '45555554', '45555554', '34444443')
    L.art('f', 1.9 - 2, 2.15, boot_f, {**levels(1.0, .09), 'o': ('glow', .8)}, bone='left_shin', mirror=False, along=.4)
    L.art('r', -2.6, 2.15, tuple(r + r[-1] + r[-1] for r in boot_r), KB2, bone='left_shin', mirror=False, along=.4)
    L.art('k', -3.9, 2.15, boot_r, KB2, bone='left_shin', mirror=False, along=.4)
    m.at('left_shin'); m.box(.03, 4.5, 1.55, 1.8, 2.3, 3.2, 'pri', skip='bk', order=.5, decals=plain); m.box(.0, 4.6, -.42, -.2, -2.6, 3.3, 'dark', skip='t', order=.3, decals=plain)
    sole(m, ring='sec', mat='dark')

    # ------------------------------------------------ small cells, bent normals, the other side
    for q in m.quads:
        if q['flags'] & F_EMISSIVE: q['n'] = np.array(q['n'])
    m.split(0, 2.0); axis = dict(left_arm=6., left_forearm=6., left_leg=1.95, left_shin=1.95)
    soften(m, 0, axis)
    half = [q for q in m.quads if 'left' in q['bone']]; rest = [q for q in m.quads if 'left' not in q['bone']]; m.quads = rest + half; m.mirror(len(rest))
    return m
