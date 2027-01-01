"""Machines of the multiverse. Block space as in machines.py: origin = centre of the controller's floor, +z = front."""
import math
from meshlib import Mesh, Mat, rot
import machines as M          # machines.py adds these to its own list at the end


def mats(**k):
    return M.mats(**{**dict(hull=Mat((54, 58, 68), gloss=.55, wear=.02, hi=.4), plate=Mat((212, 217, 226), gloss=.5, noise=.015, wear=.012, wearc=(128, 132, 142)), deep=Mat((26, 28, 34), gloss=.45, hi=.4), trim=Mat((132, 140, 156), gloss=.75, brush=.07),
                            blue=Mat((36, 74, 132), gloss=.6, wear=.015, wearc=(150, 160, 180)), gold=Mat((206, 160, 78), gloss=.7, brush=.05), pane=Mat((150, 215, 245), gloss=.9, glass=30, noise=0, brush=0, grad=0), fire=Mat((255, 214, 150), glow=True)), **k})


def around(m, n, draw, off=0., at=(0, 0, 0)):
    for i in range(n):
        s = m.mark(); draw(i); m.transform(s, rot('y', i * 360 / n + off), at)


def omega_forge():
    m = Mesh('omega_forge', mats(), density=1.5, space='block'); m.bone('frame')
    # ---- plinth in two steps, armoured edge, light line all the way round
    m.box(-56, 56, 0, 4.2, -40, 40, 'hull', bevel=.9, skip='b', decals={'f': [('v', i / 9) for i in range(1, 9)] + [('hazard', .36, .15, .64, .8)], 'l': [('v', i / 6) for i in range(1, 6)], 'r': [('v', i / 6) for i in range(1, 6)], 'k': [('v', i / 9) for i in range(1, 9)]})
    m.box(-54.4, 54.4, 4.2, 4.7, -38.4, 38.4, 'glow', skip='tb'); m.box(-54.6, 54.6, 4.7, 6, -38.6, 38.6, 'deep', bevel=.4, skip='b', decals={'t': [('v', i / 8) for i in range(1, 8)] + [('h', i / 5) for i in range(1, 5)] + [('dots', .02, .03, .98, .97, 60, 40, (52, 56, 66))]})
    # ---- seat of the chamber
    m.cyl('y', (0, 6, 0), 22, 20.5, 2.4, 32, 'plate', cap1='hull'); m.ring('y', (0, 8.45, 0), 18.0, 19.6, .25, 36, 'glow'); m.cyl('y', (0, 8.4, 0), 17.4, 16.4, 3.6, 32, 'hull', cap1='deep'); m.ring('y', (0, 12.1, 0), 12.6, 15.2, .5, 32, 'trim', chamfer=.15); m.ring('y', (0, 12.2, 0), 9.2, 10.6, .25, 32, 'glow'); m.cyl('y', (0, 12, 0), 8, 6.6, 1.8, 20, 'trim', cap1='deep')
    def clamp(i):
        m.hexa([(-2.6, 6, 16), (2.6, 6, 16), (-1.9, 15.6, 14.0), (1.9, 15.6, 14.0), (-2.6, 6, 24), (2.6, 6, 24), (-1.9, 13.6, 18.4), (1.9, 13.6, 18.4)], 'plate' if i % 2 else 'blue', bevel=.5, decals={'f': [('h', .5)]}); m.box(-.7, .7, 7.6, 12.6, 21.2, 21.9, 'glow')
    around(m, 8, clamp, 22.5)
    # ---- four pylons, leaning in, with conduits
    for z, lean in ((-30, 1), (31, -1)):
        s = m.mark(); zs = 1 if z < 0 else -1; d0, d1 = (z - 8, z + 8) if z < 0 else (z - 6, z + 7)
        m.box(41.5, 56, 6, 20, d0, d1, 'plate', bevel=1.0, decals={'r': [('v', .5), ('vent', .12, .3, .42, .75, 5)], 'f': [('h', .5), ('rect', .2, .6, .8, .85, 'blue')], 'l': [('vent', .2, .3, .8, .7, 5)], 'k': [('h', .5)]}); m.box(40.8, 56.5, 18.6, 21.2, d0 - .5, d1 + .5, 'blue', bevel=.45)
        m.hexa([(43.5, 21, d0 + 1.2), (55.4, 21, d0 + 1.2), (42, 80, d0 + 2), (54, 80, d0 + 2), (43.5, 21, d1 - 1.2), (55.4, 21, d1 - 1.2), (42, 80, d1 - 2), (54, 80, d1 - 2)], 'hull', bevel=1., decals={'l': [('h', i / 8) for i in range(1, 8)], 'r': [('h', i / 8) for i in range(1, 8)] + [('v', .5)], 'f': [('h', i / 6) for i in range(1, 6)], 'k': [('h', i / 6) for i in range(1, 6)]})
        m.box(41.9, 43.4, 24, 76, (d0 + d1) / 2 - 1.5, (d0 + d1) / 2 + 1.5, 'trim', bevel=.35); m.box(41.5, 42.0, 26, 74, (d0 + d1) / 2 - .6, (d0 + d1) / 2 + .6, 'glow')
        for y in (34, 50, 66): m.box(41.6, 56.2, y, y + 2.4, d0 + .6, d1 - .6, 'plate', bevel=.5); m.box(56.0, 56.5, y + 5, y + 10, (d0 + d1) / 2 - 2, (d0 + d1) / 2 + 2, 'glow')
        for o in (-3.6, 3.6): m.cyl('y', (57.2 if False else 55.2, 21, (d0 + d1) / 2 + o), 1.1, 1.1, 58, 8, 'copper' if o > 0 else 'rubber')
        m.mirror(s)
    # ---- roof: two cross beams, ring beam, cable trays
    for z0, z1 in ((-38, -22), (24, 36)):
        m.box(-56, 56, 80, 92, z0, z1, 'hull', bevel=1.1, decals={'f': [('v', i / 10) for i in range(1, 10)] + [('hazard', .0, .1, .09, .9), ('hazard', .91, .1, 1, .9)], 'k': [('v', i / 10) for i in range(1, 10)], 't': [('h', .5)]}); m.box(-40, 40, 84.4, 87.4, z1 - .2, z1 + .4, 'glow' if z0 > 0 else 'trim')
        m.box(-30, 30, 91.6, 93.6, z0 + 2, z1 - 2, 'plate', bevel=.6, decals={'t': [('vent', .1, .2, .9, .8, 14)]})
    s = m.mark(); m.box(42, 56, 81.5, 90.5, -24, 26, 'hull', bevel=.9, decals={'r': [('v', i / 5) for i in range(1, 5)], 'l': [('v', i / 5) for i in range(1, 5)]}); m.box(18, 23, 83, 89, -24, 26, 'trim', bevel=.7); m.cyl('z', (30, 88, -24), 1.6, 1.6, 50, 8, 'copper'); m.cyl('z', (34, 86.5, -24), 1.2, 1.2, 50, 8, 'rubber'); m.mirror(s)
    m.box(-15, 15, 92, 95.4, 35.0, 37.2, 'blue', bevel=.5, decals={'f': [('rect', .06, .25, .94, .75, 'gold')]}) if False else m.box(-15, 15, 82.6, 89.6, 35.8, 37.0, 'blue', bevel=.4, decals={'f': [('rect', .05, .2, .95, .8, 'deep'), ('rect', .08, .3, .92, .7, 'gold')]})
    m.ring('y', (0, 86, 0), 15, 20.5, 7, 32, 'plate', chamfer=.9); m.ring('y', (0, 81.9, 0), 15.6, 19.6, .5, 32, 'glow', sign=-1)
    # ---- power trunk behind the chamber
    m.box(-22, 22, 6, 17, -39.4, -28, 'plate', bevel=.9, decals={'f': [('v', .25), ('v', .5), ('v', .75), ('vent', .03, .3, .22, .8, 5), ('vent', .78, .3, .97, .8, 5)], 'k': [('v', .33), ('v', .66), ('vent', .36, .2, .64, .8, 8)]}); m.box(-10, 10, 17, 80, -38, -30, 'hull', bevel=.9, decals={'f': [('h', i / 9) for i in range(1, 9)], 'k': [('h', i / 7) for i in range(1, 7)]})
    m.box(-1.6, 1.6, 20, 78, -30.2, -29.6, 'glow'); s = m.mark(); m.cyl('y', (14, 17, -34), 2.8, 2.8, 63, 12, 'copper'); m.cyl('y', (19.4, 17, -34.4), 1.9, 1.9, 63, 10, 'rubber')
    for y in (26, 42, 58, 74): m.box(9.4, 22, y, y + 2.6, -37.6, -30.4, 'trim', bevel=.4); m.cyl('y', (14, y + 6, -34), 3.3, 3.3, 3.4, 12, 'glow')
    m.mirror(s); m.cyl('z', (0, 11, -40.2), 4.6, 4.6, 1.4, 14, 'trim', cap0='deep'); m.disc('z', (0, 11, -40.25), 2.6, 12, 'amber', sign=-1)
    # ---- platforms with rails on both sides, and a ladder up to each
    s = m.mark(); m.box(27, 44, 27.4, 30.2, -24, 24, 'hull', bevel=.6, decals={'t': [('dots', .03, .02, .97, .98, 12, 34, (78, 84, 96))], 'l': [('hazard', 0, .1, 1, .9)]}); m.box(28, 42, 26.4, 27.5, -22, 22, 'trim', bevel=.2)
    for z in (-22.5, -11, 0, 11, 22.5): m.cyl('y', (28.2, 30, z), .6, .6, 9.6, 6, 'trim')
    for y in (34.6, 39.2): m.cyl('z', (28.2, y, -23), .55, .55, 46, 6, 'gold')
    for z in (-16, 16): M.beam(m, (44, 14, z), (29, 27, z), 2.4, 2.4, 'trim', bevel=.4)
    for i in range(7): m.box(28.8, 34.8, 7.6 + i * 2.9, 8.3 + i * 2.9, 24.0, 25.0, 'trim')
    m.cyl('y', (28.6, 6, 24.5), .55, .55, 24, 6, 'trim'); m.cyl('y', (35.0, 6, 24.5), .55, .55, 24, 6, 'trim'); m.mirror(s)
    # ---- console in front on the right, material hoppers on the left
    m.hexa([(14, 6, 28), (34, 6, 28), (15, 19, 29), (33, 19, 29), (14, 6, 38), (34, 6, 38), (15, 15.4, 36.6), (33, 15.4, 36.6)], 'plate', bevel=.8, decals={'f': [('vent', .1, .15, .45, .5, 4), ('rect', .6, .2, .9, .6, 'blue')], 'k': [('h', .5)]}); m.hexa([(13, 18.8, 27.6), (35, 18.8, 27.6), (13, 20.2, 27.6), (35, 20.2, 27.6), (13, 15.0, 38.2), (35, 15.0, 38.2), (13, 16.4, 38.2), (35, 16.4, 38.2)], 'deep', bevel=.3, decals={'t': [('dots', .08, .2, .6, .85, 10, 4, (110, 220, 255)), ('dots', .68, .2, .92, .85, 4, 4, (255, 190, 90))]})
    for x in (-32, -20): m.box(x - 5, x + 5, 6, 15, 28, 38, 'blue', bevel=.6, decals={'f': [('h', .5), ('rect', .3, .62, .7, .74, 'trim')]}); m.box(x - 5.4, x + 5.4, 15, 16.4, 27.6, 38.4, 'plate', bevel=.35, decals={'t': [('rect', .12, .12, .88, .88, 'deep')]})
    # ---- what moves
    for n, y, r0, r1, c in (('ring_a', 24, 17.2, 20.2, 'plate'), ('ring_b', 37, 19.0, 22.4, 'hull'), ('ring_c', 50, 17.2, 20.2, 'plate')):
        m.bone(n, (0, y, 0)); m.ring('y', (0, y + 1.5, 0), r0, r1, 3.0, 36, c, chamfer=.5); m.ring('y', (0, y + .4, 0), r0 - .35, r0, .8, 36, 'glow')
        def tooth(i, y=y, r0=r0, r1=r1): m.box(-2.2, 2.2, y - 2.3, y + 2.3, r0 - 2.6, r1 + 1.2, 'trim' if i % 2 else 'blue', bevel=.5); m.cyl('z', (0, y, r0 - 4.4), .35, .9, 2.0, 8, 'copper', cap0='core')
        around(m, 6, tooth)
    m.bone('crown', (0, 78, 0)); m.cyl('y', (0, 66, 0), 9.4, 11, 9, 24, 'plate', cap0='deep', cap1='hull'); m.ring('y', (0, 66.0, 0), 5.6, 7.8, .3, 28, 'glow', sign=-1); m.cyl('y', (0, 75, 0), 8, 8, 10, 20, 'hull', cap1='hull'); m.cyl('y', (0, 60.6, 0), 1.2, 4.2, 5.6, 14, 'gold', cap0='core')
    def claw(i): m.hexa([(-1.3, 58.2, 9.0), (1.3, 58.2, 9.0), (-1.8, 72, 10), (1.8, 72, 10), (-1.0, 57.6, 10.6), (1.0, 57.6, 10.6), (-1.8, 72, 13.4), (1.8, 72, 13.4)], 'blue' if i % 2 else 'trim', bevel=.4); m.box(-.5, .5, 60, 70, 12.2, 12.9, 'glow')
    around(m, 6, claw, 30)
    for i, (x, z) in enumerate(((47.5, -30), (-47.5, -30), (47.5, 31.5), (-47.5, 31.5))): m.bone(f'piston_{i}', (x, 74, z)); m.cyl('y', (x - math.copysign(8.4, x), 52, z), 1.5, 1.5, 22, 10, 'chrome'); m.cyl('y', (x - math.copysign(8.4, x), 48.5, z), 2.4, 2.4, 5, 12, 'gold', cap0='deep', cap1='deep')
    m.bone('carriage', (0, 86, 0)); m.box(-42, 42, 78.6, 82.4, -2.2, 2.2, 'trim', bevel=.6, decals={'f': [('dots', .02, .3, .98, .7, 40, 1, (40, 44, 52))]})
    m.bone('status', (0, 0, 0)); s = m.mark(); m.box(40.4, 40.9, 22, 25, -33, -27, 'status'); m.box(44, 54, 87.6, 88.8, 35.9, 36.5, 'status'); m.mirror(s)
    m.bone('glass')
    def pane(i):
        a = math.pi / 14; r = 15.6; m.poly([(-r * math.sin(a), 12.6, r * math.cos(a)), (r * math.sin(a), 12.6, r * math.cos(a)), (r * math.sin(a), 57.5, r * math.cos(a)), (-r * math.sin(a), 57.5, r * math.cos(a))], 'pane')
    around(m, 14, pane)
    return m


def forge_arm():
    m = M.gantry_arm(mats(yellow=Mat((206, 212, 222), gloss=.5, noise=.012, wear=.015, wearc=(120, 126, 138)), dark=Mat((44, 52, 72), gloss=.5, hi=.35), black=Mat((24, 27, 34), gloss=.5, hi=.4)), 'forge_arm'); return m


def multiverse_monitor():
    m = Mesh('multiverse_monitor', mats(), density=3, space='block'); m.bone('frame')
    m.cyl('y', (0, 0, 0), 8, 7.6, 2.2, 8, 'hull', cap1='deep'); m.ring('y', (0, 2.3, 0), 6.0, 6.8, .2, 24, 'glow'); m.cyl('y', (0, 2.2, 0), 5.0, 3.6, 4.6, 12, 'plate', cap1='hull'); m.ring('y', (0, 5.4, 0), 3.9, 4.8, .8, 16, 'gold', chamfer=.2)
    around(m, 4, lambda i: (m.hexa([(-1.4, 0, 5.2), (1.4, 0, 5.2), (-.9, 7.6, 3.2), (.9, 7.6, 3.2), (-1.4, 0, 7.9), (1.4, 0, 7.9), (-.9, 7.6, 4.8), (.9, 7.6, 4.8)], 'blue', bevel=.35, decals={'f': [('h', .5)]}), m.box(-.35, .35, 2.4, 6.4, 6.1, 6.6, 'glow')), 45)
    m.cyl('y', (0, 6.8, 0), 4.6, 6.2, 1.6, 20, 'hull', cap1='deep'); m.ring('y', (0, 8.6, 0), 5.0, 6.1, .5, 24, 'trim', chamfer=.15); m.disc('y', (0, 8.5, 0), 3.0, 16, 'core')
    m.hexa([(-6.4, 6.8, 5.0), (6.4, 6.8, 5.0), (-6.4, 7.6, 5.0), (6.4, 7.6, 5.0), (-6.8, 5.2, 8.0), (6.8, 5.2, 8.0), (-6.8, 6.0, 8.0), (6.8, 6.0, 8.0)], 'deep', bevel=.25, decals={'t': [('dots', .06, .15, .94, .85, 12, 3, (120, 225, 255))]})
    m.bone('ring_a', (0, 13, 0)); m.ring('y', (0, 13.3, 0), 6.6, 7.2, .6, 32, 'gold', chamfer=.12); m.box(-.5, .5, 12.5, 13.5, 6.4, 7.5, 'trim', bevel=.15)
    m.bone('ring_b', (0, 13, 0)); m.ring('y', (0, 13.25, 0), 5.6, 6.1, .5, 30, 'trim', chamfer=.1); m.box(-.45, .45, 12.6, 13.4, 5.4, 6.3, 'glow')
    return m


def dimensional_scanner():
    m = Mesh('dimensional_scanner', mats(), density=3, space='block'); m.bone('frame')
    m.box(-8, 8, 0, 3.2, -8, 8, 'hull', bevel=.5, decals={'f': [('v', .33), ('v', .66), ('rect', .38, .25, .62, .75, 'blue')], 'k': [('vent', .2, .2, .8, .8, 6)]}); m.box(-7.2, 7.2, 3.2, 3.6, -7.2, 7.2, 'glow', skip='tb'); m.box(-7.4, 7.4, 3.6, 5.2, -7.4, 7.4, 'plate', bevel=.4)
    m.hexa([(-6.4, 5.2, 3.0), (6.4, 5.2, 3.0), (-6.4, 9.4, 3.8), (6.4, 9.4, 3.8), (-6.8, 5.2, 7.6), (6.8, 5.2, 7.6), (-6.8, 6.4, 7.4), (6.8, 6.4, 7.4)], 'deep', bevel=.3, decals={'t': [('dots', .06, .2, .62, .9, 9, 4, (110, 225, 255)), ('dots', .7, .2, .94, .9, 3, 4, (255, 190, 90))], 'f': [('h', .5)]})
    s = m.mark(); m.box(5.4, 7.8, 5.2, 15.4, -3.4, .2, 'plate', bevel=.45, decals={'r': [('h', .33), ('h', .66)]}); m.box(5.0, 5.5, 7, 14, -2.2, -1.0, 'glow'); m.cyl('x', (4.9, 15.2, -1.6), 1.8, 1.8, 3.0, 14, 'blue', cap0='gold', cap1='gold'); m.mirror(s)
    m.cyl('y', (0, 5.2, -4.4), 2.6, 2.2, 3.4, 14, 'trim', cap1='deep'); m.cyl('y', (0, 8.6, -4.4), 1.0, .8, 1.4, 10, 'copper', cap1='core')
    m.bone('hoop', (0, 15.2, -1.6)); m.ring('z', (0, 15.2, -.7), 4.2, 5.2, 1.8, 32, 'plate', chamfer=.3); m.ring('z', (0, 15.2, -1.2), 3.95, 4.2, .8, 32, 'glow')
    for i in range(6):
        s = m.mark(); m.box(-.8, .8, 4.0, 6.0, -1.3, 1.3, 'trim' if i % 2 else 'blue', bevel=.25); m.cyl('y', (0, 3.0, 0), .2, .5, 1.1, 6, 'copper', cap0='core'); m.transform(s, rot('z', i * 60 + 30), (0, 15.2, -1.6))
    m.bone('hoop2', (0, 15.2, -1.6)); m.ring('z', (0, 15.2, -1.3), 2.6, 3.1, .6, 26, 'gold', chamfer=.1)
    return m


def spatial_anchor():
    m = Mesh('spatial_anchor', mats(), density=3, space='block'); m.bone('frame')
    m.cyl('y', (0, 0, 0), 7.8, 7.0, 2.6, 6, 'hull', cap1='deep'); m.ring('y', (0, 2.75, 0), 4.6, 5.6, .25, 24, 'glow')
    around(m, 3, lambda i: (m.hexa([(-1.7, 0, 4.0), (1.7, 0, 4.0), (-1.1, 14, 2.6), (1.1, 14, 2.6), (-2.0, 0, 8), (2.0, 0, 8), (-1.1, 14.6, 4.4), (1.1, 14.6, 4.4)], 'plate', bevel=.45, decals={'f': [('h', .33), ('h', .66)]}), m.box(-.4, .4, 3.5, 12.5, 5.6 - .6, 7.0 - .6, 'glow'), m.box(-2.3, 2.3, 0, 1.8, 6.4, 8.0, 'blue', bevel=.35)))
    m.cyl('y', (0, 2.6, 0), 2.8, 2.0, 5.0, 12, 'trim', cap1='deep'); m.cyl('y', (0, 7.6, 0), 1.1, .7, 2.2, 10, 'copper', cap1='core')
    m.ring('y', (0, 15.4, 0), 2.4, 4.8, 1.6, 18, 'hull', chamfer=.3); m.ring('y', (0, 14.0, 0), 2.6, 4.0, .2, 18, 'glow', sign=-1)
    m.bone('spike', (0, 22, 0)); m.cyl('y', (0, 17.6, 0), .1, 1.7, 4.4, 6, 'plate'); m.cyl('y', (0, 22.0, 0), 1.7, .1, 7.4, 6, 'plate'); m.ring('y', (0, 22.3, 0), 1.6, 2.2, .6, 12, 'gold', chamfer=.1)
    m.bone('orbit', (0, 22, 0)); m.ring('y', (0, 22.3, 0), 5.2, 5.9, .6, 30, 'trim', chamfer=.12)
    around(m, 3, lambda i: m.box(-.9, .9, 21.2, 22.8, 4.7, 6.5, 'blue', bevel=.25), 60)
    return m


def reality_stabilizer():
    m = Mesh('reality_stabilizer', mats(), density=2, space='block'); m.bone('frame')
    m.box(-24, 24, 0, 4.4, -24, 24, 'hull', bevel=.9, skip='b', decals={k: [('v', i / 6) for i in range(1, 6)] + [('hazard', .36, .2, .64, .8)] for k in 'flrk'}); m.box(-22.8, 22.8, 4.4, 4.9, -22.8, 22.8, 'glow', skip='tb'); m.box(-23, 23, 4.9, 6.4, -23, 23, 'deep', bevel=.4, skip='b', decals={'t': [('dots', .03, .03, .97, .97, 26, 26, (52, 56, 66))]})
    m.cyl('y', (0, 6.4, 0), 12, 11, 2.4, 28, 'plate', cap1='hull'); m.ring('y', (0, 8.9, 0), 8.4, 9.6, .25, 30, 'glow'); m.cyl('y', (0, 8.8, 0), 7.6, 5.4, 9, 20, 'hull', cap1='deep'); m.ring('y', (0, 14.6, 0), 6.0, 7.6, 2.0, 22, 'gold', chamfer=.3)
    def pylon(i):
        m.hexa([(-3.8, 6.4, 20), (3.8, 6.4, 20), (-2.6, 40, 20.5), (2.6, 40, 20.5), (-3.8, 6.4, 29.6), (3.8, 6.4, 29.6), (-2.6, 40, 26.5), (2.6, 40, 26.5)], 'plate', bevel=.7, decals={'f': [('h', i / 5) for i in range(1, 5)], 'r': [('h', i / 5) for i in range(1, 5)], 'l': [('h', i / 5) for i in range(1, 5)]})
        m.hexa([(-2.6, 40, 20.5), (2.6, 40, 20.5), (-1.9, 56, 12.5), (1.9, 56, 12.5), (-2.6, 40, 26.5), (2.6, 40, 26.5), (-1.9, 57.4, 16.0), (1.9, 57.4, 16.0)], 'blue', bevel=.6, decals={'f': [('h', .5)]})
        m.box(-.9, .9, 10, 38, 19.6, 20.6, 'glow'); m.box(-4.4, 4.4, 6.4, 11, 19.2, 30.4, 'blue', bevel=.6); m.cyl('y', (2.9, 10.6, 20.4), .8, .8, 29, 7, 'copper'); m.cyl('y', (-2.9, 10.6, 20.4), .8, .8, 29, 7, 'rubber'); m.cyl('z', (0, 55.8, 9.4), .5, 1.5, 4.2, 10, 'gold', cap0='core')
    around(m, 4, pylon, 45)
    m.hexa([(-7, 6.4, 15), (7, 6.4, 15), (-6.4, 19, 16), (6.4, 19, 16), (-7, 6.4, 23), (7, 6.4, 23), (-6.4, 15.4, 22), (6.4, 15.4, 22)], 'plate', bevel=.6, decals={'f': [('vent', .15, .15, .85, .5, 4)]}); m.hexa([(-7.6, 18.8, 14.6), (7.6, 18.8, 14.6), (-7.6, 20, 14.6), (7.6, 20, 14.6), (-7.6, 15, 23.4), (7.6, 15, 23.4), (-7.6, 16.2, 23.4), (7.6, 16.2, 23.4)], 'deep', bevel=.25, decals={'t': [('dots', .08, .2, .92, .85, 12, 4, (110, 220, 255))]})
    for k, r, a in (('ring_a', 15.0, 'plate'), ('ring_b', 12.0, 'gold'), ('ring_c', 9.0, 'trim')):
        m.bone(k, (0, 40, 0)); m.ring('y', (0, 41.0, 0), r - 1.9, r, 2.0, 40, a, chamfer=.4); m.ring('y', (0, 40.3, 0), r - 2.15, r - 1.9, .6, 40, 'glow')
        around(m, 4, lambda i, r=r: m.box(-1.2, 1.2, 38.5, 41.5, r - 2.4, r + .7, 'blue', bevel=.3), 45 if k == 'ring_b' else 0)
    m.bone('core', (0, 40, 0)); m.ell((0, 40, 0), (3.6, 3.6, 3.6), 'core', nlat=8, nlon=16)
    m.bone('status', (0, 0, 0)); around(m, 4, lambda i: m.box(-3, 3, 7.4, 8.4, 30.2, 30.8, 'status'), 45)
    return m


def earthbreaker():
    m = Mesh('earthbreaker', mats(red=Mat((150, 34, 36), gloss=.55, wear=.02, wearc=(190, 160, 150))), density=1.7, space='block'); m.bone('frame')
    m.box(-40, 40, 0, 5, -40, 40, 'hull', bevel=1., skip='b', decals={k: [('v', i / 8) for i in range(1, 8)] + [('hazard', .0, .15, .14, .85), ('hazard', .86, .15, 1, .85)] for k in 'flrk'}); m.box(-38.6, 38.6, 5, 5.6, -38.6, 38.6, 'glow', skip='tb'); m.box(-39, 39, 5.6, 7.4, -39, 39, 'deep', bevel=.4, skip='b', decals={'t': [('dots', .02, .02, .98, .98, 44, 44, (50, 52, 60)), ('hazard', .02, .02, .98, .05), ('hazard', .02, .95, .98, .98)]})
    m.cyl('y', (0, 7.4, 0), 26, 24, 4, 36, 'red', cap1='hull'); m.ring('y', (0, 11.5, 0), 20.5, 22.5, .3, 40, 'glow'); m.cyl('y', (0, 11.4, 0), 19.6, 17, 8, 28, 'hull', cap1='deep'); m.ring('y', (0, 20, 0), 12.5, 16.4, 1.2, 28, 'trim', chamfer=.3)
    def leg(i):
        m.box(-7, 7, 7.4, 20, 33, 48, 'hull', bevel=1., decals={'f': [('h', .5), ('rect', .2, .2, .8, .45, 'red')], 'r': [('vent', .2, .2, .8, .8, 5)], 'l': [('vent', .2, .2, .8, .8, 5)]}); m.box(-7.6, 7.6, 18.6, 21, 32.4, 48.6, 'red', bevel=.5)
        m.hexa([(-5, 21, 36), (5, 21, 36), (-3.4, 42, 27), (3.4, 42, 27), (-5, 21, 46.5), (5, 21, 46.5), (-3.4, 46, 33), (3.4, 46, 33)], 'plate', bevel=.9, decals={'f': [('h', .33), ('h', .66)], 'r': [('h', .5)], 'l': [('h', .5)]})
        m.box(-1.3, 1.3, 9, 17.6, 47.6, 48.9, 'glow'); m.cyl('y', (6.0, 7.4, 31), 1.4, 1.4, 14, 8, 'copper'); m.cyl('y', (-6.0, 7.4, 31), 1.4, 1.4, 14, 8, 'copper'); M.beam(m, (0, 12, 31) if False else (0, 13, 33), (0, 13, 20), 4, 4, 'trim', bevel=.5); m.cyl('z', (0, 38, 17.5), 1.6, 2.6, 11.5, 12, 'gold', cap0='core')
    around(m, 4, leg, 45)
    m.hexa([(-9, 7.4, 27), (9, 7.4, 27), (-8, 21, 28), (8, 21, 28), (-9, 7.4, 39), (9, 7.4, 39), (-8, 17, 37.6), (8, 17, 37.6)], 'plate', bevel=.8, decals={'f': [('rect', .1, .2, .5, .6, 'red'), ('vent', .6, .2, .92, .6, 3)]}); m.hexa([(-10, 20.8, 26.6), (10, 20.8, 26.6), (-10, 22.2, 26.6), (10, 22.2, 26.6), (-10, 16.6, 39.4), (10, 16.6, 39.4), (-10, 18, 39.4), (10, 18, 39.4)], 'deep', bevel=.3, decals={'t': [('dots', .08, .2, .62, .85, 9, 4, (255, 120, 90)), ('dots', .7, .2, .92, .85, 3, 4, (110, 220, 255))]})
    m.bone('barrel', (0, 20, 0)); m.cyl('y', (0, 18, 0), 11.4, 10, 12, 24, 'plate', cap1='hull'); m.cyl('y', (0, 30, 0), 7.4, 6.6, 34, 20, 'hull', cap1='deep'); m.ring('y', (0, 30.4, 0), 7.4, 9.2, .4, 24, 'glow')
    def fin(i): m.hexa([(-1.5, 28, 7.0), (1.5, 28, 7.0), (-1.1, 76, 7.2), (1.1, 76, 7.2), (-1.5, 28, 11.6), (1.5, 28, 11.6), (-1.1, 79.5, 9.4), (1.1, 79.5, 9.4)], 'plate' if i % 2 else 'red', bevel=.4, decals={'r': [('h', j / 6) for j in range(1, 6)], 'l': [('h', j / 6) for j in range(1, 6)]}); m.box(-.5, .5, 34, 74, 10.0, 11.0, 'glow')
    around(m, 6, fin); m.cyl('y', (0, 64, 0), 5.4, 5.8, 5, 18, 'gold', cap1='core')
    for n, y, r in (('coil_a', 40, 13.4), ('coil_b', 52, 13.0), ('coil_c', 64, 12.6)):
        m.bone(n, (0, y, 0)); m.ring('y', (0, y + 1.8, 0), r - 1.4, r + 1.6, 3.6, 32, 'trim', chamfer=.5); m.ring('y', (0, y + .6, 0), r + 1.6, r + 1.95, 1.2, 32, 'glow'); around(m, 8, lambda i, y=y, r=r: m.box(-1.5, 1.5, y - 2.5, y + 2.5, r - 1.9, r + 2.4, 'copper' if i % 2 else 'hull', bevel=.35))
    m.bone('iris', (0, 80, 0)); m.ring('y', (0, 82, 0), 8.2, 12.2, 3.6, 30, 'hull', chamfer=.7); m.ring('y', (0, 82.1, 0), 8.8, 9.6, .2, 30, 'glow')
    m.bone('status', (0, 0, 0)); around(m, 4, lambda i: m.box(-5, 5, 21.2, 22.2, 47.4, 48.8, 'status'), 45)
    return m


MACHINES = dict(omega_forge=omega_forge, forge_arm=forge_arm, multiverse_monitor=multiverse_monitor, dimensional_scanner=dimensional_scanner, spatial_anchor=spatial_anchor, reality_stabilizer=reality_stabilizer, earthbreaker=earthbreaker)
