"""Gantry and machinery. Block space: origin = centre of the block's floor, +z = front."""
import math
from meshlib import Mesh, Mat, render, rot


def mats(**k):
    m = dict(white=Mat((206, 210, 216), gloss=.35, noise=.02, wear=.02, wearc=(120, 122, 128)), grey=Mat((108, 113, 122), gloss=.35, wear=.03), dark=Mat((48, 51, 58), gloss=.2, hi=.35), steel=Mat((150, 155, 164), gloss=.75, brush=.09),
             yellow=Mat((250, 190, 24), gloss=.45, noise=.012, wear=.03, wearc=(92, 78, 58)), chrome=Mat((204, 210, 220), gloss=.6, brush=.06), silver=Mat((190, 196, 206), gloss=.6, brush=.05),
             red=Mat((226, 104, 30), gloss=.45), gold=Mat((66, 72, 84), gloss=.5), black=Mat((22, 24, 28), gloss=.4, hi=.4), rubber=Mat((34, 34, 36), gloss=.05), copper=Mat((184, 108, 62), gloss=.7, brush=.1),
             glow=Mat((140, 228, 255), glow=True), core=Mat((235, 252, 255), glow=True), amber=Mat((255, 178, 60), glow=True), status=Mat((255, 255, 255), glow=True), holo=Mat((90, 205, 255), glow=True, glass=True))
    m.update(k); return m


def beam(m, a, b, w, d, mat, **k):
    """rectangular strut between two points in the x-y or z-y plane"""
    import numpy as np
    a, b = np.array(a, float), np.array(b, float); y = b - a; L = np.linalg.norm(y); y /= L
    z = np.array([0, 0, 1.]) if abs(y[2]) < .9 else np.array([1., 0, 0]); x = np.cross(y, z); x /= np.linalg.norm(x); z = np.cross(x, y)
    s = m.mark(); m.box(-w / 2, w / 2, 0, L, -d / 2, d / 2, mat, **k); m.transform(s, np.stack([x, y, z], 1), a)


def gantry():
    m = Mesh('gantry', mats(), density=1.5, space='block'); m.bone('frame')
    hz = [('hazard', 0, 0, 1, .28)]
    # ---- platform
    m.box(-40, 40, 0, 4.6, -24, 24, 'grey', bevel=.8, skip='b', decals={'f': [('hazard', 0, .2, 1, .75)], 't': [('v', i / 5) for i in range(1, 5)] + [('h', 1 / 3), ('h', 2 / 3)]})
    m.box(-38.5, 38.5, 4.6, 5.6, -22.5, 22.5, 'dark', bevel=.3, skip='b', decals={'t': [('dots', .02, .03, .98, .97, 46, 26, (74, 78, 88))]})
    m.cyl('y', (0, 5.6, 0), 19.5, 18.5, 1.6, 28, 'white', cap1='grey'); m.ring('y', (0, 7.5, 0), 15.6, 17.4, .4, 32, 'steel'); m.ring('y', (0, 7.35, 0), 14.2, 15.4, .2, 32, 'glow'); m.ring('y', (0, 7.3, 0), 6.0, 13.6, .2, 24, 'black')
    for i in range(8):
        s = m.mark(); m.box(-1.1, 1.1, 7.2, 7.8, 6.6, 13.2, 'steel', bevel=.25); m.transform(s, rot('y', i * 45 + 22.5))
    m.disc('y', (0, 7.4, 0), 5.6, 16, 'dark'); s = m.mark()
    m.box(2.2, 5.6, 7.3, 8.0, -2.6, 3.8, 'steel', bevel=.3, decals={'t': [('vent', .15, .1, .85, .9, 5)]}); m.mirror(s)
    # ---- side towers: stepped C-frames
    s = m.mark()
    m.box(31, 40, 5, 17, -20, 2, 'white', bevel=1., decals={'r': [('v', .5), ('vent', .1, .3, .42, .8, 5)], 'f': [('h', .5)], 'l': [('v', .4)]}); m.box(30.4, 40.4, 15.8, 18.2, -20.4, 2.4, 'red', bevel=.4)
    m.hexa([(33, 18, -19), (40, 18, -19), (34.5, 64, -17), (40, 64, -17), (33, 18, -3), (40, 18, -3), (34.5, 64, -5), (40, 64, -5)], 'grey', bevel=.9, decals={'l': [('h', i / 7) for i in range(1, 7)], 'r': [('h', i / 5) for i in range(1, 5)] + [('v', .5)], 'f': hz})
    m.box(32.4, 34.2, 21, 60, -12.6, -9.4, 'steel', bevel=.3, decals={'l': [('dots', .3, .02, .7, .98, 1, 24, (40, 42, 48))]})
    for y in (24, 38, 52): m.box(33.0, 40.6, y, y + 2.2, -18.8, -2.8, 'dark', bevel=.4); m.box(40.5, 40.9, y + 4, y + 9, -13, -9, 'glow')
    m.cyl('y', (37, 18, .4), 1.1, 1.1, 48, 8, 'copper'); m.cyl('y', (39, 18, -1.6), .8, .8, 48, 8, 'rubber')
    m.hexa([(31, 62, -20), (40, 62, -20), (27, 72, -20), (40, 72, -20), (31, 62, 8), (40, 62, 0), (27, 72, 14), (40, 72, 14)], 'white', bevel=1., decals={'r': [('h', .4), ('v', .6)], 'f': hz})
    m.cyl('x', (31.5, 28, -3), 4.2, 3.6, 4.0, 14, 'dark', cap0='steel'); m.cyl('x', (32.4, 54, -3), 4.2, 3.6, 4.0, 14, 'dark', cap0='steel')
    m.mirror(s)
    # ---- overhead: main beam, twin rails, light bars
    m.box(-40, 40, 71, 79, -20, -12, 'grey', bevel=1., decals={'f': [('v', i / 9) for i in range(1, 9)], 't': [('h', .5)], 'k': [('v', i / 9) for i in range(1, 9)]}); m.box(-40, 40, 71, 77, 8, 14, 'grey', bevel=.9, decals={'f': [('hazard', 0, .1, 1, .9)], 'k': [('v', i / 9) for i in range(1, 9)]})
    for z in (-9, 4.2): m.box(-34, 34, 70.5, 72.5, z, z + 3, 'steel', bevel=.35)
    for x in (-24, -8, 8, 24): m.box(x - 2, x + 2, 73, 77, -12, 8, 'dark', bevel=.6)
    s = m.mark(); m.box(4, 21, 70.0, 71.0, 9.3, 12.6, 'black', bevel=.2); m.box(4.6, 20.4, 69.8, 70.0, 9.9, 12.0, 'core'); m.box(4, 21, 70.0, 71.0, -18, -14, 'black', bevel=.2); m.box(4.6, 20.4, 69.8, 70.0, -17.4, -14.6, 'core'); m.mirror(s)
    m.box(-10, 10, 78.5, 80, -19, -13, 'red', bevel=.4); m.box(-13, 13, 72.6, 77.2, 13.9, 14.7, 'red', bevel=.35, decals={'f': [('rect', .06, .3, .94, .7, 'gold')]})
    # ---- back wall: ribs, ducts, tool lockers
    m.bone('wall')
    s = m.mark(); m.box(12, 31, 5.5, 26, -23, -18, 'white', bevel=.8, decals={'f': [('v', .33), ('v', .66), ('h', .5), ('vent', .7, .58, .95, .9, 5)]}); m.box(11, 32, 25.6, 27.4, -23.4, -17.4, 'red', bevel=.35)
    beam(m, (32, 27, -21), (6, 70, -20), 3.0, 3.0, 'grey', bevel=.5); beam(m, (12, 27, -21), (31, 66, -20), 2.4, 2.4, 'dark', bevel=.4); m.cyl('y', (8.6, 5.5, -20.5), 1.6, 1.6, 66, 10, 'copper'); m.cyl('y', (5.2, 5.5, -20.8), 1.1, 1.1, 66, 8, 'rubber')
    for y in (14, 30, 46, 62): m.box(3.6, 10.8, y, y + 1.8, -22.9, -18.4, 'steel', bevel=.3)
    m.mirror(s); m.box(-3.4, 3.4, 5.5, 71, -22.6, -19.2, 'dark', bevel=.5, decals={'f': [('h', i / 13) for i in range(1, 13)]}); m.box(-.8, .8, 9, 68, -19.3, -18.9, 'glow')
    # ---- power coupling at the back
    m.cyl('z', (0, 5, -24.0), 4.0, 4.0, 3.0, 12, 'steel', cap0='dark'); m.disc('z', (0, 5, -24.05), 2.2, 10, 'amber', sign=-1)
    # ---- where the cuffs wait, and the feet of the two arms that stand on the floor
    s = m.mark(); m.box(17.5, 25.5, 26.6, 29.4, -20.5, -12.2, 'dark', bevel=.4); m.box(18.4, 20.0, 29, 32.0, -17.0, -12.4, 'steel', bevel=.3); m.box(23.0, 24.6, 29, 32.0, -17.0, -12.4, 'steel', bevel=.3); m.mirror(s)
    m.bone('frame'); s = m.mark(); m.cyl('y', (25, 5.4, -11), 4.6, 4.0, 1.6, 12, 'dark', cap1='steel')
    for i in range(6): q = m.mark(); m.cyl('y', (3.4, 6.9, 0), .45, .4, .5, 6, 'black', cap1='steel'); m.transform(q, rot('y', i * 60 + 15), (25, 0, -11))
    m.mirror(s)
    # ---- control console (front right) and parts cart (front left)
    m.hexa([(26, 5.5, 13), (39, 5.5, 13), (27, 21, 14), (38, 21, 14), (26, 5.5, 22), (39, 5.5, 22), (27, 18, 20), (38, 18, 20)], 'white', bevel=.8, decals={'f': [('vent', .2, .15, .8, .4, 3), ('h', .7)], 'k': [('h', .6)]}); m.hexa([(24.5, 20.6, 12.0), (40, 20.6, 12.0), (24.5, 23.6, 12.0), (40, 23.6, 12.0), (24.5, 16.6, 23.0), (40, 16.6, 23.0), (24.5, 18.6, 23.4), (40, 18.6, 23.4)], 'dark', bevel=.5, decals={'t': [('rect', .06, .1, .94, .9, 'black'), ('dots', .1, .15, .55, .8, 8, 5, (110, 220, 255)), ('dots', .64, .15, .9, .8, 3, 4, (255, 180, 70))]})
    m.box(-39, -25, 5.5, 14, 10, 22, 'red', bevel=.7, decals={'f': [('h', .33), ('h', .66), ('rect', .4, .8, .6, .88, 'steel'), ('rect', .4, .47, .6, .55, 'steel'), ('rect', .4, .14, .6, .22, 'steel')], 'r': [('v', .5)]}); m.box(-39.5, -24.5, 14, 15, 9.5, 22.5, 'steel', bevel=.3)
    m.cyl('x', (-37, 16.4, 13), 1.2, 1.2, 8, 8, 'steel', cap0='dark', cap1='dark'); m.box(-34, -28, 15, 16.8, 16.5, 20, 'gold', bevel=.4); m.cyl('y', (-36.6, 15, 18.5), 1.6, 1.3, 2.4, 10, 'grey', cap1='glow')
    # ---- moving parts
    m.bone('ring', (0, 0, 0)); m.ring('y', (0, 1.4, 0), 19.6, 22.0, 2.8, 32, 'white', chamfer=.6); m.ring('y', (0, .3, 0), 19.3, 19.65, .6, 32, 'glow')
    for i in range(6):
        s = m.mark(); m.box(-2.2, 2.2, -2.0, 2.0, 21.2, 23.4, 'red' if i % 2 else 'dark', bevel=.4); m.transform(s, rot('y', i * 60 + 30))
    m.bone('carriage', (0, 70, 0)); m.box(-5, 5, 67.6, 70.8, -10, 8.4, 'dark', bevel=.7, decals={'f': [('h', .5)]}); m.box(-6, 6, 69.4, 73.2, -9.4, -5.6, 'red', bevel=.5); m.box(-6, 6, 69.4, 73.2, 3.8, 7.6, 'red', bevel=.5); m.cyl('y', (0, 65.6, -1), 3.6, 4.2, 2.4, 14, 'steel', cap0='dark')
    m.bone('status', (0, 0, 0)); s = m.mark(); m.box(29.5, 30.6, 19, 26, -11, -9, 'status'); m.box(33.0, 39.0, 64, 65.2, -4.95, -4.6, 'status'); m.mirror(s); m.box(-9, 9, 79.9, 80.5, -17, -15, 'status'); m.box(25.4, 39.2, 23.2, 23.7, 12.3, 12.8, 'status')
    return m


def gantry_arm(paint=None, name='gantry_arm'):
    """articulated arm of an assembly line, segments point along +y; the renderer solves the joints with two-bone IK"""
    m = Mesh(name, paint or mats(), density=2.5, space='block')
    m.bone('mount'); m.cyl('y', (0, -2.2, 0), 4.0, 3.5, 2.6, 14, 'dark', cap0='dark', cap1='steel'); m.cyl('y', (0, .3, 0), 2.9, 2.5, .9, 14, 'yellow', cap1='dark'); m.ell((0, 0, 0), (2.6, 2.6, 2.6), 'black', nlat=6, nlon=12)
    # ---- upper arm: a heavy casting with a dark recess in both sides, balancers behind it, hoses along the front
    m.bone('upper'); m.cyl('x', (-3.1, 0, 0), 2.9, 2.9, 6.2, 14, 'yellow', cap0='dark', cap1='dark')
    m.taper(1.2, 9, (-2.6, 2.6, -2.3, 2.3), (-2.3, 2.3, -2.0, 2.0), 'yellow', bevel=.55, decals={'f': [('h', .3)], 'k': [('h', .3)]}); m.taper(8.8, 20.2, (-2.2, 2.2, -1.9, 1.9), (-1.8, 1.8, -1.6, 1.6), 'yellow', bevel=.5, decals={'f': [('hazard', 0, .80, 1, .97)], 'k': [('hazard', 0, .80, 1, .97)]})
    s = m.mark(); m.hexa([(2.05, 10.2, -1.0), (2.42, 10.2, -1.0), (1.75, 17.0, -.8), (2.12, 17.0, -.8), (2.05, 10.2, 1.0), (2.42, 10.2, 1.0), (1.75, 17.0, .8), (2.12, 17.0, .8)], 'black', bevel=.12)
    m.cyl('y', (1.5, 2.4, -2.9), .8, .8, 9.2, 8, 'black', cap0='dark', cap1='steel'); m.cyl('y', (1.5, 11.4, -2.9), .42, .42, 7.2, 8, 'chrome'); m.box(.7, 2.3, 17.6, 19.4, -3.5, -1.5, 'dark', bevel=.2)
    m.cyl('y', (.75, 3.2, 2.5), .5, .5, 15.6, 6, 'rubber'); m.mirror(s)
    for y in (5.0, 11.2, 17.2): m.box(-1.6, 1.6, y, y + 1.1, 1.5, 3.1, 'dark', bevel=.18)
    # ---- fore-arm: motors at the elbow, slim beam, black wrist
    m.bone('lower'); m.cyl('x', (-3.0, 0, 0), 2.5, 2.5, 6.0, 14, 'dark', cap0='yellow', cap1='yellow'); s = m.mark(); m.cyl('x', (2.9, 0, 0), 1.3, 1.1, .7, 10, 'black', cap1='steel'); m.mirror(s)
    m.taper(1, 6.4, (-2.1, 2.1, -2.3, 1.9), (-1.8, 1.8, -1.9, 1.7), 'yellow', bevel=.45, decals={'k': [('vent', .2, .2, .8, .8, 4)]}); m.taper(6.2, 17.4, (-1.55, 1.55, -1.5, 1.5), (-1.1, 1.1, -1.1, 1.1), 'yellow', bevel=.38, decals={'r': [('h', .5)], 'l': [('h', .5)]})
    m.cyl('y', (0, 2, 2.3), .55, .5, 14.5, 6, 'rubber'); m.box(-.9, .9, 8.6, 9.6, 1.1, 2.9, 'dark', bevel=.15); m.box(-.9, .9, 14.6, 15.6, .9, 2.8, 'dark', bevel=.15); m.box(-.3, .3, 7.4, 12.6, -1.62, -1.45, 'glow')
    m.cyl('y', (0, 17.2, 0), 1.45, 1.35, 2.4, 12, 'black', cap0='dark', cap1='steel'); m.cyl('y', (0, 19.6, 0), 1.1, 1.1, 1.5, 12, 'chrome')
    m.bone('tool'); m.cyl('y', (0, -1.2, 0), 1.5, 1.5, 2.3, 12, 'black', cap0='dark', cap1='dark'); m.cyl('y', (0, 1.0, 0), 1.8, 1.4, 1.5, 12, 'yellow', cap0='dark', cap1='dark'); m.cyl('y', (0, 2.5, 0), .5, .16, 3.7, 8, 'copper', cap1='core')
    for i, z in (('a', 1), ('b', -1)):
        m.bone('claw_' + i, (0, 2.2, .9 * z), 'tool'); s = m.mark(); m.hexa([(-.7, 2.1, .7), (.7, 2.1, .7), (-.42, 6.4, .7), (.42, 6.4, .7), (-.7, 2.1, 1.7), (.7, 2.1, 1.7), (-.42, 5.3, 2.3), (.42, 5.3, 2.3)], 'dark', bevel=.15)
        if z < 0: m.transform(s, rot('y', 180))
    return m


def gantry_cuff():
    """machine that runs along a limb: a yellow carriage with two bright rings turning against each other; its axis is y, the lug for the arm points to +x"""
    m = Mesh('gantry_cuff', mats(), density=3, space='block'); m.bone('body')
    m.ring('y', (0, 1.5, 0), 6.7, 8.3, 3.0, 24, 'yellow', chamfer=.35, inner='black'); m.ring('y', (0, -1.5, 0), 6.7, 8.3, .1, 24, 'dark', sign=-1)
    for i in range(8):                                                       # clamps that hold the bearings
        s = m.mark(); m.box(6.5, 8.9, -1.9, 1.9, -1.0, 1.0, 'dark', bevel=.3, decals={'r': [('v', .5)]}); m.box(8.8, 9.05, -.5, .5, -.35, .35, 'glow' if i % 2 else 'black'); m.transform(s, rot('y', i * 45 + 22.5))
    m.box(7.6, 12.2, -1.7, 1.7, -2.2, 2.2, 'dark', bevel=.4, decals={'t': [('hazard', .3, .1, 1, .9)], 'b': [('hazard', .3, .1, 1, .9)]}); m.cyl('x', (12.0, 0, 0), 1.3, 1.1, 1.8, 10, 'steel', cap1='black')
    s = m.mark(); m.cyl('y', (6.4, -1.9, 5.6), 1.5, 1.5, 3.8, 10, 'black', cap0='dark', cap1='dark'); m.cyl('y', (6.4, -1.9, -5.6), 1.5, 1.5, 3.8, 10, 'black', cap0='dark', cap1='dark'); m.mark()
    for z in (5.6, -5.6): m.cyl('y', (6.4, -2.1, z), .7, .7, 4.2, 8, 'steel', cap0='copper', cap1='copper')
    for k, (y, d) in dict(a=(1, 1), b=(-1, -1)).items():
        m.bone('ring_' + k); m.ring('y', (0, 3.7 * y, 0), 5.6, 7.3, 2.1, 30, 'chrome', sign=y, chamfer=.28, inner='steel'); m.ring('y', (0, 1.62 * y, 0), 5.6, 7.3, .04, 30, 'steel', sign=-y)
        for i in range(12):                                                  # teeth, so that one sees it turn
            s = m.mark(); m.box(5.9, 7.0, min(3.55 * y, 4.35 * y), max(3.55 * y, 4.35 * y), -.62, .62, 'steel' if i % 3 else 'red', bevel=.14); m.transform(s, rot('y', i * 30 + 7 * d))
        for i in range(6):
            s = m.mark(); m.box(4.75, 5.8, min(1.9 * y, 3.4 * y), max(1.9 * y, 3.4 * y), -.42, .42, 'chrome', bevel=.14); m.cyl('x', (4.5, 2.65 * y, 0), .16, .34, .5, 6, 'copper', cap0='core'); m.transform(s, rot('y', i * 60 + 15 * d))
        for i in range(3):
            s = m.mark(); m.box(6.9, 7.6, min(2.0 * y, 3.2 * y), max(2.0 * y, 3.2 * y), -1.5, 1.5, 'steel', bevel=.2); m.transform(s, rot('y', i * 120 + 40 * d))
    return m


def gantry_spine():
    """chassis that goes on the back first: origin at the base of the neck, -z away from the wearer, sizes in pixels of the gantry; the yoke lets go of it"""
    m = Mesh('gantry_spine', mats(), density=5, space='block'); m.bone('frame', (0, 0, -1.9))
    for i in range(9):                                                       # vertebrae
        y = -1.5 - i * 1.12; m.box(-.62, .62, y - .82, y, -3.05, -1.95, 'silver', bevel=.16); m.box(-.3, .3, y - .60, y - .22, -3.2, -3.0, 'steel', bevel=.06)
    s = m.mark()
    m.hexa([(3.0, -10.6, -2.7), (3.75, -10.6, -2.7), (3.0, -.7, -2.7), (3.75, -.7, -2.7), (3.0, -10.6, -1.95), (3.75, -10.6, -1.95), (3.0, -.7, -1.95), (3.75, -.7, -1.95)], 'silver', bevel=.14)
    m.box(1.75, 2.2, -10.4, -1.0, -2.6, -1.95, 'silver', bevel=.1)
    for i in range(7):                                                       # ribs with holes between them
        y = -1.35 - i * 1.42; m.hexa([(.55, y - .95, -2.75), (3.1, y - .70, -2.65), (.55, y - .45, -2.75), (3.1, y - .22, -2.65), (.55, y - .95, -2.05), (3.1, y - .70, -2.0), (.55, y - .45, -2.05), (3.1, y - .22, -2.0)], 'steel' if i % 2 else 'silver', bevel=.08)
    m.box(1.7, 3.95, -2.1, -.1, -2.95, -1.95, 'silver', bevel=.2, decals={'k': [('dots', .12, .15, .88, .85, 5, 4, (30, 32, 36))]})     # shoulder blades
    m.box(3.80, 4.1, -10.4, -8.9, -2.6, 1.6, 'steel', bevel=.1); m.mirror(s); m.box(-3.9, 3.9, -11.0, -9.6, -2.85, -1.95, 'silver', bevel=.18, decals={'k': [('dots', .04, .2, .96, .8, 12, 2, (30, 32, 36))]})
    m.bone('collar', (0, 0, -4.4)); s = m.mark(); m.box(3.95, 4.7, -.55, .55, -4.4, 4.4, 'chrome', bevel=.16); m.mirror(s); m.box(-4.7, 4.7, -.55, .75, -4.75, -4.05, 'chrome', bevel=.16); m.box(-1.6, 1.6, -1.6, .6, -4.5, -2.6, 'steel', bevel=.2)
    m.bone('clasp', (0, 0, 4.3)); m.box(-4.7, 4.7, -.55, .35, 4.0, 4.65, 'chrome', bevel=.16)
    m.bone('yoke'); m.box(-3.4, 3.4, 1.4, 3.6, -5.6, -3.2, 'yellow', bevel=.4, decals={'k': [('hazard', .05, .2, .95, .8)]}); m.box(-1.5, 1.5, 3.4, 5.6, -5.4, -3.4, 'dark', bevel=.3); m.cyl('y', (0, 5.4, -4.4), 1.3, 1.0, 1.6, 12, 'chrome', cap1='black')
    s = m.mark(); m.cyl('y', (2.6, 3.4, -4.4), .45, .45, 2.2, 6, 'rubber'); m.mirror(s)
    s = m.mark(); m.bone('hook_left', (2.6, 2.4, -4.4), 'yoke'); m.hexa([(2.1, -2.4, -4.0), (3.1, -2.4, -4.0), (2.1, 1.6, -5.0), (3.1, 1.6, -5.0), (2.1, -2.4, -3.0), (3.1, -2.4, -3.0), (2.1, 1.6, -4.0), (3.1, 1.6, -4.0)], 'black', bevel=.18); m.mirror(s)
    return m


def generator():
    m = Mesh('flux_core_generator', mats(), density=3, space='block'); m.bone('frame')
    m.box(-8, 8, 0, 2.4, -8, 8, 'grey', bevel=.5, decals={k: [('hazard', .1, .25, .9, .7)] for k in 'frlk'}); m.cyl('y', (0, 2.4, 0), 7.2, 6.4, 1.2, 16, 'white', cap1='dark')
    for i in range(4):
        s = m.mark(); m.hexa([(5.2, 2, -1.3), (7.6, 2, -1.3), (6.2, 13.6, -1.0), (7.6, 13.6, -1.0), (5.2, 2, 1.3), (7.6, 2, 1.3), (6.2, 13.6, 1.0), (7.6, 13.6, 1.0)], 'white', bevel=.35, decals={'r': [('h', .5)]}); m.box(4.2, 7.8, 12.6, 14.4, -1.5, 1.5, 'red', bevel=.3); m.box(7.55, 7.8, 5, 10, -.4, .4, 'glow'); m.transform(s, rot('y', 45 + 90 * i))
    m.ring('y', (0, 15.4, 0), 4.2, 7.0, 1.6, 20, 'steel', chamfer=.4); m.ring('y', (0, 4.2, 0), 3.4, 5.4, .8, 20, 'copper', chamfer=.2)
    m.box(-2.6, 2.6, 2.4, 6.4, 6.4, 7.9, 'dark', bevel=.3, decals={'f': [('rect', .12, .2, .88, .85, 'black'), ('dots', .2, .3, .8, .8, 4, 2, (120, 225, 255))]})
    m.bone('coil', (0, 9, 0)); m.ring('y', (0, 9.8, 0), 3.7, 4.9, 1.6, 20, 'steel', chamfer=.25)
    for i in range(10):
        s = m.mark(); m.box(-.62, .62, 7.9, 10.1, 3.4, 5.2, 'copper', bevel=.2); m.transform(s, rot('y', i * 36))
    m.bone('coil2', (0, 12, 0)); m.ring('y', (0, 12.6, 0), 2.6, 3.3, .9, 16, 'gold', chamfer=.15); m.bone('core', (0, 9, 0)); m.ell((0, 9, 0), (2.1, 3.6, 2.1), 'core', nlat=6, nlon=12); m.ring('y', (0, 9.2, 0), 2.6, 3.3, .4, 20, 'glow'); m.ring('y', (0, 6.4, 0), 2.6, 3.2, .3, 20, 'glow')
    return m


def storage():
    m = Mesh('energy_storage', mats(), density=3, space='block'); m.bone('frame'); m.box(-8, 8, 0, 2.6, -8, 8, 'grey', bevel=.5, decals={'f': [('v', .5)]}); m.box(-8, 8, 13.4, 16, -8, 8, 'white', bevel=.6, decals={'t': [('rect', .3, .3, .7, .7, 'dark'), ('dots', .34, .34, .66, .66, 3, 3, (120, 225, 255))], 'f': [('v', .33), ('v', .66)]})
    for i in range(4):
        s = m.mark(); m.box(5.6, 8, 2.4, 13.6, 5.6, 8, 'white', bevel=.4); m.box(6.2, 8.1, 6.2, 9.8, 6.2, 8.1, 'red', bevel=.2); m.cyl('y', (3.4, 2.6, 3.4), 2.5, 2.5, .9, 12, 'steel', cap1='steel'); m.cyl('y', (3.4, 12.5, 3.4), 2.5, 2.5, .9, 12, 'steel', cap0='steel'); m.transform(s, rot('y', 90 * i))
    m.box(-1, 1, 2.4, 13.6, -1, 1, 'copper', bevel=.2); m.bone('level', (0, 3.5, 0))
    for i in range(4):
        s = m.mark(); m.cyl('y', (3.4, 3.5, 3.4), 1.7, 1.7, 9.0, 12, 'glow', cap1='core'); m.transform(s, rot('y', 90 * i))
    m.bone('glass'); 
    for i in range(4):
        s = m.mark(); m.cyl('y', (3.4, 3.5, 3.4), 2.15, 2.15, 9.0, 12, 'pane'); m.transform(s, rot('y', 90 * i))
    return m


def fabricator():
    m = Mesh('component_fabricator', mats(), density=3, space='block'); m.bone('frame'); m.box(-8, 8, 0, 5, -8, 8, 'white', bevel=.6, decals={'f': [('rect', .08, .2, .42, .75, 'dark'), ('dots', .12, .3, .38, .7, 4, 2, (255, 180, 70)), ('vent', .55, .2, .92, .8, 4)], 'r': [('vent', .2, .2, .8, .8, 4)], 'l': [('vent', .2, .2, .8, .8, 4)]}); m.box(-7, 7, 5, 5.8, -7, 7, 'dark', bevel=.2, decals={'t': [('dots', .05, .05, .95, .95, 9, 9, (80, 200, 235))]})
    m.box(-8, 8, 13, 16, -8, 8, 'white', bevel=.7, decals={'f': [('rect', .3, .3, .7, .7, 'red')], 't': [('vent', .2, .2, .8, .8, 6)]}); m.box(-8, 8, 5, 13.2, -8, -6.4, 'grey', bevel=.3)
    s = m.mark(); m.box(6.4, 8, 5, 13.2, -7, -4.6, 'grey', bevel=.3); m.box(6.4, 8, 5, 13.2, 6.0, 8, 'red', bevel=.3); m.box(4.6, 5.2, 12.2, 13, -5.5, 6.5, 'steel'); m.mirror(s); m.box(-6, 6, 12.7, 13.1, 5.6, 6.2, 'core')
    m.bone('gantry_x', (0, 12, 0)); m.box(-5.6, 5.6, 11.2, 12.2, -.7, .7, 'steel', bevel=.2); m.bone('head', (0, 11, 0)); m.box(-1.3, 1.3, 9.4, 12.4, -1.3, 1.3, 'red', bevel=.3); m.cyl('y', (0, 7.8, 0), .2, .8, 1.6, 10, 'copper', cap0='core'); m.bone('beam', (0, 5.8, 0)); m.cyl('y', (0, 5.8, 0), .22, .16, 2.1, 6, 'core')
    m.bone('glass'); m.box(-6.4, 6.4, 5.2, 13, 6.9, 7.1, 'pane', skip='tblr'); m.box(6.9, 7.1, 5.2, 13, -4.6, 6, 'pane', skip='tbfk'); m.box(-7.1, -6.9, 5.2, 13, -4.6, 6, 'pane', skip='tbfk'); return m


def table():
    m = Mesh('assembly_table', mats(), density=3, space='block'); m.bone('frame'); m.box(-8, 8, 10, 12.6, -8, 8, 'white', bevel=.5, decals={'f': [('rect', .1, .25, .5, .75, 'dark'), ('rect', .6, .3, .9, .7, 'red')], 't': [('rect', .16, .16, .84, .84, 'dark'), ('dots', .18, .18, .82, .82, 7, 7, (90, 205, 240))]}); s = m.mark(); m.hexa([(4.6, 0, -7.4), (7.6, 0, -7.4), (5.6, 10, -6.4), (7.4, 10, -6.4), (4.6, 0, 7.4), (7.6, 0, 7.4), (5.6, 10, 6.4), (7.4, 10, 6.4)], 'grey', bevel=.45, decals={'r': [('v', .5), ('h', .5)]}); m.cyl('y', (6.2, 12.6, -5.8), 1.5, 1.3, 1.2, 12, 'dark', cap1='steel'); m.mirror(s)
    m.box(-5.6, 5.6, 2, 7, -5.4, 4.6, 'red', bevel=.5, decals={'f': [('h', .5), ('rect', .4, .68, .6, .78, 'steel'), ('rect', .4, .2, .6, .3, 'steel')]}); m.ring('y', (0, 12.8, .6), 3.6, 4.2, .2, 20, 'glow'); m.box(-7, 7, 12.6, 15.8, -7.9, -7.1, 'dark', bevel=.25, decals={'f': [('dots', .06, .2, .94, .8, 12, 3, (110, 220, 255))]})
    s = m.mark(); m.bone('arm_left', (6.2, 13.8, -5.8)); m.box(5.7, 6.7, 13.2, 19.4, -6.3, -5.3, 'white', bevel=.2); m.cyl('x', (5.4, 19.4, -5.8), .9, .9, 1.6, 10, 'red', cap0='red', cap1='red'); m.bone('tip_left', (6.2, 19.4, -5.8), 'arm_left'); m.box(5.85, 6.55, 18.9, 19.9, -5.8, .2, 'white', bevel=.18); m.cyl('y', (6.2, 17.2, -.2), .12, .5, 1.8, 8, 'copper', cap0='core'); m.mirror(s); return m


def computer():
    m = Mesh('research_computer', mats(), density=3, space='block'); m.bone('frame'); m.hexa([(-8, 0, -6), (8, 0, -6), (-8, 9, -7), (8, 9, -7), (-8, 0, 5), (8, 0, 5), (-8, 7.4, 8), (8, 7.4, 8)], 'white', bevel=.6, decals={'f': [('v', .3), ('v', .7), ('vent', .35, .2, .65, .8, 5)], 'r': [('h', .4)], 'l': [('h', .4)]}); m.hexa([(-7.4, 8.4, -6), (7.4, 8.4, -6), (-7.4, 9.7, -6), (7.4, 9.7, -6), (-7.4, 7.0, 7.3), (7.4, 7.0, 7.3), (-7.4, 7.9, 7.5), (7.4, 7.9, 7.5)], 'black', bevel=.25, decals={'t': [('dots', .06, .12, .62, .62, 11, 5, (120, 225, 255)), ('dots', .68, .12, .94, .62, 4, 5, (255, 180, 70)), ('h', .74)]})
    m.box(-8, 8, 8.4, 11, -8, -5.8, 'grey', bevel=.4); m.cyl('y', (0, 10.6, -6.9), 1.4, 1.0, 1.4, 12, 'steel', cap1='glow'); s = m.mark(); m.box(6.8, 8, 10.6, 13.4, -7.8, -6, 'red', bevel=.3); m.mirror(s)
    m.bone('screens', (0, 12, -6)); m.poly([(-5.4, 12.6, -5.8), (5.4, 12.6, -5.8), (5.4, 20.6, -6.6), (-5.4, 20.6, -6.6)], 'holo'); m.poly([(-11.2, 12.8, -2.4), (-5.9, 12.6, -5.6), (-5.9, 19.6, -6.3), (-11.2, 19.2, -3.0)], 'holo'); m.poly([(5.9, 12.6, -5.6), (11.2, 12.8, -2.4), (11.2, 19.2, -3.0), (5.9, 19.6, -6.3)], 'holo'); return m


def holo_display():
    m = Mesh('holo_display', mats(), density=3, space='block'); m.bone('frame'); m.cyl('y', (0, 0, 0), 8, 7.4, 2.4, 16, 'white', cap1='grey'); m.cyl('y', (0, 2.4, 0), 6.4, 5.4, 1.4, 16, 'dark', cap1='black'); m.ring('y', (0, 4.0, 0), 4.6, 5.2, .3, 20, 'glow'); m.ell((0, 3.6, 0), (1.7, 1.1, 1.7), 'core', lat=(0, 90), nlat=3, nlon=10)
    for i in range(4):
        s = m.mark(); m.hexa([(-1.5, 0, 6), (1.5, 0, 6), (-1.0, 3.6, 5), (1.0, 3.6, 5), (-1.5, 0, 8), (1.5, 0, 8), (-1.0, 3.6, 6.8), (1.0, 3.6, 6.8)], 'red', bevel=.3); m.transform(s, rot('y', 90 * i + 45))
    m.bone('ring', (0, 4.4, 0)); 
    for i in range(3):
        s = m.mark(); m.ring('y', (0, 4.7, 0), 3.2, 4.1, .5, 24, 'gold', a0=0, a1=5, chamfer=.1); m.transform(s, rot('y', 120 * i))
    return m


def charging_station():
    m = Mesh('charging_station', mats(), density=2.5, space='block'); m.bone('frame'); m.box(-8, 8, 0, 2, -8, 8, 'grey', bevel=.5, decals={'f': [('hazard', .05, .2, .95, .8)]}); m.cyl('y', (0, 2, .6), 6.8, 6.4, .8, 20, 'white', cap1='dark'); m.ring('y', (0, 3.0, .6), 4.8, 5.6, .2, 24, 'glow')
    m.hexa([(-3.4, 1, -8), (3.4, 1, -8), (-2.6, 33, -8), (2.6, 33, -8), (-3.4, 1, -5.6), (3.4, 1, -5.6), (-2.6, 33, -6.2), (2.6, 33, -6.2)], 'white', bevel=.6, decals={'f': [('h', .3), ('h', .6), ('v', .5)], 'k': [('vent', .2, .1, .8, .4, 6), ('h', .6)]}); m.box(-3.2, 3.2, 13.6, 15.4, -8.4, -5.4, 'red', bevel=.3); m.box(-.7, .7, 4, 31, -6.1, -5.55, 'glow')
    s = m.mark(); m.hexa([(2.4, 30.5, -8), (5, 31.5, -8), (2.4, 34, -8), (6.4, 34.6, -8), (2.4, 30.5, -5.8), (5, 31.5, -5.8), (2.4, 34, -5.8), (6.4, 34.6, -5.8)], 'grey', bevel=.4); m.mirror(s)
    m.bone('clamp_left', (3.2, 21.5, -7)); s = m.mark(); m.hexa([(3, 20, -7.8), (8.4, 20, -7.2), (3, 23, -7.8), (8.4, 23, -7.2), (3, 20, -6.4), (8.2, 20, -5.6), (3, 23, -6.4), (8.2, 23, -5.6)], 'red', bevel=.35); m.box(7.4, 8.8, 20.6, 22.4, -6.4, -1.6, 'steel', bevel=.3); m.cyl('z', (8.1, 21.5, -1.6), .5, .3, .5, 8, 'glow', cap1='core'); m.mirror(s); return m


def armor_bay():
    """One case of the hall of armor, three blocks tall. Two glass doors turn outwards; the light comes from the lintel."""
    m = Mesh('armor_bay', mats(shell=Mat((58, 62, 70), gloss=.55, wear=.02), inner=Mat((34, 37, 43), gloss=.35, hi=.35), pane=Mat((170, 215, 235), gloss=.9, glass=26, noise=0, brush=0, grad=0)), density=2.5, space='block'); m.bone('frame')
    # plinth, with a lit edge and a turntable
    m.box(-8, 8, 0, 4.4, -8, 6.6, 'shell', bevel=.3, decals={'f': [('h', .72), ('vent', .3, .2, .7, .5, 6)]}); m.box(-7.4, 7.4, .9, 3.0, 6.5, 7.1, 'dark', bevel=.25, decals={'f': [('rect', .06, .3, .3, .7, 'red'), ('rect', .7, .3, .94, .7, 'red')]}); m.box(-7.9, 7.9, 3.7, 4.0, 6.55, 6.95, 'glow')
    m.cyl('y', (0, 4.4, -.4), 6.7, 6.3, 1.0, 24, 'grey', cap1='dark'); m.ring('y', (0, 5.55, -.4), 5.0, 5.7, .15, 28, 'glow'); m.disc('y', (0, 5.5, -.4), 3.2, 16, 'steel')
    # back wall: ribs, light lines, the coupling that charges the suit
    m.box(-8, 8, 4.4, 41, -8, -7.0, 'inner', decals={'f': [('h', i / 7) for i in range(1, 7)] + [('v', .25), ('v', .75)], 'k': [('h', .25), ('h', .5), ('h', .75), ('vent', .3, .55, .7, .7, 7)]})
    s = m.mark(); m.box(4.7, 5.5, 7, 39.5, -7.1, -6.6, 'glow'); m.box(5.9, 7.2, 5.4, 40, -7.1, -6.1, 'shell', bevel=.3); m.box(2.4, 4.0, 5.4, 40, -7.1, -6.5, 'shell', bevel=.2); m.mirror(s)
    m.box(-2, 2, 20, 27.5, -7.1, -5.6, 'grey', bevel=.5, decals={'f': [('h', .5)]}); m.cyl('z', (0, 23.8, -5.7), 1.3, .9, 1.0, 12, 'steel', cap1='core')
    # partitions: thin, so that a wall of bays reads as one hall
    s = m.mark(); m.box(7.35, 8, 4.4, 41, -7.2, 5.4, 'shell', skip='tb', decals={'l': [('h', .33), ('h', .66), ('v', .3)], 'r': [('h', .33), ('h', .66), ('v', .3)]}); m.box(7.1, 7.4, 8, 37, 4.5, 5.1, 'glow'); m.mirror(s)
    # lintel with the name plate, downlights behind it
    m.box(-8, 8, 41, 48, -8, 5.8, 'shell', bevel=.35, decals={'t': [('vent', .2, .2, .8, .5, 8)], 'k': [('h', .5)]}); m.box(-7.2, 7.2, 41.9, 47.1, 5.7, 6.3, 'black', bevel=.2); m.box(-8, 8, 40.6, 41.1, -8, 5.8, 'dark')
    for x in (-4.4, 0, 4.4): m.cyl('y', (x, 40.0, 1.6), 1.25, 1.25, .7, 10, 'steel', cap0='core')
    m.bone('status', (0, 0, 0)); m.box(-7.0, 7.0, 41.45, 41.75, 5.9, 6.2, 'status')
    # shown only where no other bay follows
    for n, x in (('left', 1), ('right', -1)):
        m.bone('trim_' + n); m.box(*sorted((x * 7.2, x * 8)), 0, 48, 4.6, 7.0, 'steel', bevel=.3, decals={'f': [('h', i / 6) for i in range(1, 6)]}); m.box(*sorted((x * 7.95, x * 8.0)), 5, 40, -6, 4, 'shell', skip='tb')
    # arms that hold the suit at the shoulders
    for n, x in (('left', 1), ('right', -1)):
        m.bone('clamp_' + n, (x * 6.6, 27, -5.6)); m.box(*sorted((x * 5.4, x * 6.9)), 26.2, 27.8, -6.6, -1.8, 'red', bevel=.3); m.box(*sorted((x * 4.6, x * 6.6)), 26.4, 27.6, -2.6, -1.4, 'steel', bevel=.3)
    # doors: glass in a slim frame, hinged at the outside
    for n, x in (('left', 1), ('right', -1)):
        m.bone('door_' + n, (x * 7.4, 0, 5.9)); lo, hi = sorted((x * .12, x * 7.3)); o = sorted((x * 6.6, x * 7.3)); i = sorted((x * .12, x * .62))
        m.box(*o, 4.7, 40.4, 5.6, 6.2, 'steel', bevel=.15); m.box(*i, 4.7, 40.4, 5.6, 6.2, 'steel', bevel=.12); m.box(lo, hi, 39.6, 40.4, 5.6, 6.2, 'steel', bevel=.12); m.box(lo, hi, 4.7, 5.6, 5.6, 6.2, 'steel', bevel=.12)
        m.box(*sorted((x * .8, x * 1.5)), 19, 25, 6.15, 6.55, 'dark', bevel=.12); m.box(lo + .4, hi - .4, 5.4, 39.8, 5.84, 5.96, 'pane', skip='tblr')
    return m


def cave(**k):
    return mats(iron=Mat((66, 68, 74), gloss=.45, noise=.05, wear=.06, wearc=(150, 152, 158)), face=Mat((126, 128, 134), gloss=.75, brush=.1, wear=.04), wood=Mat((112, 78, 48), gloss=.08, noise=.07, brush=.16), dwood=Mat((78, 53, 33), gloss=.06, noise=.07, brush=.16),
                brick=Mat((104, 58, 46), gloss=.05, noise=.09), coal=Mat((26, 24, 25), gloss=.12, noise=.12), ember=Mat((255, 132, 40), glow=True), hide=Mat((92, 58, 38), gloss=.12, noise=.06), rust=Mat((122, 76, 54), gloss=.15, noise=.1), water=Mat((52, 92, 122), gloss=.95, noise=.01), **k)


def forge_anvil():
    """Anvil on a block of wood; behind it the fire, beside it the box of scraps. The face of the anvil is at 9.6: what lies on it has to stay inside the block, or it cannot be aimed at."""
    m = Mesh('forge_anvil', cave(), density=3, space='block'); m.bone('frame')
    m.box(-5.6, 5.6, 0, 3.4, -4.2, 4.2, 'wood', bevel=.4, decals={'f': [('v', .3), ('v', .62)], 't': [('v', .5)]}); m.box(-5.8, 5.8, 1.5, 2.5, -4.4, 4.4, 'iron', skip='tb'); s = m.mark()
    m.box(-4.6, 4.6, 6.4, 7.6, -3.4, 3.4, 'iron', bevel=.35); m.taper(7.6, 9.8, (-3.0, 3.0, -2.2, 2.2), (-4.6, 4.6, -3.0, 3.0), 'iron'); m.box(-5.0, 6.2, 9.8, 12.3, -3.3, 3.3, 'iron', bevel=.35); m.box(-5.0, 6.2, 12.2, 12.6, -3.3, 3.3, 'face', bevel=.15)
    m.hexa([(-8, 11.6, -.5), (-5, 9.9, -2.3), (-8, 12.5, -.5), (-5, 12.5, -2.3), (-8, 11.6, .5), (-5, 9.9, 2.3), (-8, 12.5, .5), (-5, 12.5, 2.3)], 'face', bevel=.2); m.box(6.2, 7.8, 11.0, 12.6, -2.4, 2.4, 'face', bevel=.2); m.transform(s, rot('y', 0), (0, -3, 0))
    # the hearth
    m.box(-8, 8, 0, 6.0, -8, -4.8, 'brick', bevel=.25, decals={'f': [('h', .33), ('h', .66), ('v', .2), ('v', .5), ('v', .8)], 'k': [('h', .33), ('h', .66), ('v', .3), ('v', .7)]})
    for a, b in ((-8, -7), (3.4, 4.4)): m.box(a, b, 6.0, 8.0, -8, -4.8, 'brick', bevel=.2)
    m.box(-7, 3.4, 6.0, 8.0, -8, -7.3, 'brick', bevel=.2); m.box(-7, 3.4, 6.0, 7.2, -5.4, -4.8, 'brick', bevel=.15); r = __import__('numpy').random.default_rng(4)
    for i in range(11): s = m.mark(); k = r.uniform(.7, 1.15); m.box(-k, k, -k, k, -k, k, 'coal', bevel=.25); m.transform(s, rot('y', r.uniform(0, 90)) @ rot('x', r.uniform(0, 50)), (-6.0 + i * .85, 6.1 + r.uniform(0, .4), -6.35 + r.uniform(-.12, .12)))
    # box of scraps, water
    m.box(-8, -2.6, 0, 3.6, 4.6, 8, 'dwood', bevel=.2, skip='t', decals={'f': [('h', .5), ('v', .12), ('v', .88)]}); m.box(-7.6, -3.0, 2.2, 2.6, 5.0, 7.6, 'coal')
    for i, (x, z, a, c) in enumerate(((-6.6, 6.2, 34, 'iron'), (-5.2, 6.6, -28, 'rust'), (-4.0, 5.9, 18, 'face'), (-5.9, 5.6, -50, 'rust'), (-4.6, 7.0, 62, 'iron'))):
        s = m.mark(); m.box(-1.2, 1.2, 0, 2.6, -.18, .18, c, bevel=.08); m.transform(s, rot('y', a) @ rot('z', (-1) ** i * (14 + 5 * i)), (x, 2.4, z))
    m.cyl('y', (5.2, 0, 6.3), 1.5, 1.8, 3.6, 12, 'dwood', cap1='water'); m.ring('y', (5.2, 2.7, 6.3), 1.6, 1.9, .5, 12, 'iron')
    m.bone('embers', (0, 0, 0))
    for i in range(9): s = m.mark(); k = r.uniform(.45, .8); m.box(-k, k, -k, k, -k, k, 'ember'); m.transform(s, rot('y', r.uniform(0, 90)) @ rot('x', r.uniform(0, 50)), (-5.9 + i * 1.05, 6.75 + r.uniform(-.1, .3), -6.4 + r.uniform(-.6, .6)))
    # bellows: the lower board is fixed, the upper one and the hide move
    m.box(4.5, 8, 6.0, 6.7, -8, -4.9, 'dwood', bevel=.12); m.bone('hide', (6.2, 6.7, -6.4)); m.box(4.8, 7.7, 6.7, 9.7, -7.7, -5.2, 'hide', decals={d: [('h', .33), ('h', .66)] for d in 'fklr'}); m.bone('board', (6.2, 9.7, -6.4)); m.box(4.5, 8, 9.7, 10.4, -8, -4.9, 'wood', bevel=.12); m.cyl('y', (6.2, 10.4, -6.4), .35, .5, 1.4, 8, 'dwood', cap1='dwood')
    return m


def forging_hammer():
    m = Mesh('forging_hammer', cave(), density=6, space='block'); m.bone('frame'); s = m.mark()
    m.taper(-9.6, 5.4, (-.75, .75, -.6, .6), (-.6, .6, -.5, .5), 'wood', bevel=.18, decals={'f': [('h', .06), ('h', .12), ('h', .18), ('h', .24)]}); m.box(-.95, .95, -10.2, -9.0, -.8, .8, 'iron', bevel=.2)
    m.box(-2.2, 2.2, 4.2, 7.8, -1.7, 1.7, 'iron', bevel=.3, decals={'f': [('rivets', 2, 1, 3)]}); m.box(2.2, 4.3, 3.8, 8.2, -2.1, 2.1, 'face', bevel=.45); m.hexa([(-4.5, 5.6, -1.7), (-2.2, 4.4, -1.6), (-4.5, 6.4, -1.7), (-2.2, 7.6, -1.6), (-4.5, 5.6, 1.7), (-2.2, 4.4, 1.6), (-4.5, 6.4, 1.7), (-2.2, 7.6, 1.6)], 'face', bevel=.2); m.box(-.5, .5, 7.7, 8.3, -.5, .5, 'wood')
    m.transform(s, rot('z', -45), (0, 8, 0)); return m


def earpiece():
    """Sits at the ear: origin on the side of the head, +x pointing away from it, +z to the face."""
    m = Mesh('earpiece', mats(), density=8, space='block'); m.bone('frame')
    m.cyl('x', (0, 0, 0), 1.0, .85, .55, 14, 'dark', cap1='steel'); m.ring('x', (.62, 0, 0), .42, .66, .12, 14, 'glow'); m.box(.05, .5, -.25, .25, .4, 2.6, 'dark', bevel=.12); m.box(.08, .56, -.32, .32, 2.3, 2.9, 'steel', bevel=.12)
    m.box(.0, .35, .7, 1.5, -.9, .1, 'dark', bevel=.12); m.box(.52, .6, -.08, .08, 1.0, 2.1, 'glow'); return m


def suitcase():
    """Two halves that part in the middle. Closed: 14 x 10.6 x 4.6, handle on top, front towards +z."""
    m = Mesh('mk_5_case', mats(silver=Mat((190, 194, 201), gloss=.9, noise=.015, wear=.02), redp=Mat((184, 24, 26), gloss=.75), strap=Mat((40, 42, 50), gloss=.2), inner=Mat((62, 65, 73), gloss=.35, hi=.4)), density=4, space='block'); s = m.mark(); m.bone('half_left', (3.5, 5.3, 0))
    # shell, open towards the middle
    m.hexa([(.04, 0, 1.5), (6.4, 0, 1.5), (.04, 10.6, 1.5), (6.4, 10.6, 1.5), (.04, .5, 2.3), (6.0, .5, 2.3), (.04, 10.1, 2.3), (6.0, 10.1, 2.3)], 'silver', decals={'f': [('v', .62), ('h', .16), ('h', .84)]})
    m.hexa([(.04, .5, -2.3), (6.0, .5, -2.3), (.04, 10.1, -2.3), (6.0, 10.1, -2.3), (.04, 0, -1.5), (6.4, 0, -1.5), (.04, 10.6, -1.5), (6.4, 10.6, -1.5)], 'silver', decals={'k': [('v', .4), ('h', .5)]})
    m.box(6.2, 7, .3, 10.3, -1.9, 1.9, 'silver', bevel=.35, decals={'r': [('h', .3), ('h', .7), ('vent', .25, .4, .75, .6, 3)]}); m.box(.04, 6.4, 9.9, 10.6, -1.5, 1.5, 'silver', bevel=.15); m.box(.04, 6.4, 0, .7, -1.5, 1.5, 'silver', bevel=.15)
    # coloured armour set into both faces, straps, steel corners
    m.hexa([(2.3, .9, 2.2), (5.9, .9, 2.2), (3.5, 9.7, 2.2), (5.9, 9.7, 2.2), (2.6, 1.2, 2.75), (5.6, 1.2, 2.75), (3.7, 9.4, 2.75), (5.6, 9.4, 2.75)], 'redp', decals={'f': [('h', .5), ('v', .8)]}); m.hexa([(2.3, .9, -2.75), (5.6, 1.2, -2.75), (3.7, 9.4, -2.75), (5.6, 9.4, -2.75), (2.3, .9, -2.2), (5.9, .9, -2.2), (3.5, 9.7, -2.2), (5.9, 9.7, -2.2)], 'redp', decals={'k': [('h', .33), ('h', .66)]})
    for y in (0, 9.0): m.box(5.7, 7.15, y - .1, y + 1.7, -2.45, 2.45, 'steel', bevel=.4)
    m.box(3.9, 4.9, -.06, 10.66, -2.86, 2.86, 'strap', skip='tb'); m.box(3.7, 5.1, 7.2, 8.6, 2.8, 3.0, 'steel', bevel=.1)
    # inside: folded plates, rams, light
    m.box(1.0, 6.2, .8, 9.8, -1.45, 1.45, 'inner', decals={'l': [('h', .2), ('h', .5), ('h', .8), ('v', .5), ('vent', .08, .55, .45, .78, 4), ('vent', .55, .22, .92, .46, 4)]})
    for y, h, k in ((1.2, 1.6, 'redp'), (3.1, 1.0, 'silver'), (6.4, 1.0, 'silver'), (7.8, 1.6, 'redp')): m.box(.35, 1.05, y, y + h, -1.2, 1.2, k, bevel=.18)
    for z in (-.8, .8): m.cyl('y', (.62, 4.3, z), .28, .28, 1.9, 8, 'steel')
    m.box(.5, 1.05, 4.5, 6.0, -.3, .3, 'glow')
    # latch and the ram that pushes the halves apart
    m.bone('latch_left', (2.6, 10.6, 0)); m.box(2.0, 3.2, 10.5, 11.0, -1.0, 1.0, 'dark', bevel=.15); m.box(2.3, 2.9, 10.9, 11.15, -.7, .7, 'steel')
    m.bone('strut_left', (0, 5.3, 0)); m.box(0, 1, 2.2, 2.9, -.35, .35, 'steel'); m.box(0, 1, 7.7, 8.4, -.35, .35, 'steel'); m.box(0, 1, 5.05, 5.45, .6, .95, 'copper')
    m.mirror(s)
    m.bone('handle', (0, 10.7, 0)); s = m.mark(); m.box(2.4, 3.1, 10.5, 12.1, -.4, .4, 'dark', bevel=.15); m.mirror(s); m.box(-3.1, 3.1, 11.7, 12.5, -.55, .55, 'rubber', bevel=.25)
    # what stays in the middle when it opens: a light bar on the front, frame behind it
    m.bone('core', (0, 5.3, 0)); m.box(-.9, .9, 1.4, 9.2, -1.4, 1.4, 'dark', decals={'f': [('vent', .1, .7, .9, .95, 4), ('vent', .1, .05, .9, .3, 4)]}); m.box(-1.9, 1.9, 4.2, 6.4, 1.3, 2.75, 'dark', bevel=.2); m.box(-1.5, 1.5, 4.6, 6.0, 2.7, 2.9, 'glow'); m.box(-1.0, 1.0, 5.0, 5.6, 2.88, 2.96, 'core')
    return m


def missile():
    m = Mesh('micro_missile', mats(), density=4, space='block'); m.bone('frame'); m.cyl('z', (0, 0, -3), .8, .8, 5, 10, 'white', cap0='dark'); m.cyl('z', (0, 0, 2), .8, 0, 1.8, 10, 'red'); m.disc('z', (0, 0, -3.02), .6, 8, 'amber', sign=-1)
    for i in range(4):
        s = m.mark(); m.hexa([(-.12, .7, -3), (.12, .7, -3), (-.12, 1.9, -3.4), (.12, 1.9, -3.4), (-.12, .7, -1), (.12, .7, -1), (-.12, 1.7, -2.4), (.12, 1.7, -2.4)], 'red'); m.transform(s, rot('z', 90 * i + 45))
    return m


def pod():
    """Orbital delivery shell of the Mammoth: two armoured halves around an engine spine. 76 pixels tall, feet at y = 0, opens towards +z."""
    import numpy as np
    m = Mesh('orbital_pod', mats(redp=Mat((206, 104, 28), gloss=.4, wear=.05, noise=.03), plate=Mat((120, 124, 132), gloss=.5, wear=.05), inner=Mat((52, 55, 62), gloss=.25, hi=.4), hot=Mat((255, 214, 170), glow=True)), density=2, space='block')
    # ---- base: ring to stand in, four legs, the main nozzle underneath
    m.bone('frame'); m.ring('y', (0, 2.6, 0), 12.5, 18.5, 2.6, 20, 'plate', chamfer=.6); m.ring('y', (0, 2.75, 0), 13.2, 14.4, .2, 28, 'amber'); m.disc('y', (0, .7, 0), 12.6, 16, 'dark')
    s = m.mark()
    for z in (1, -1):
        t = m.mark(); beam(m, (14.5, 2.2, 10.5), (22.5, 1.4, 17), 3.2, 2.4, 'dark'); beam(m, (15.5, 6, 11.5), (22, 1.8, 16.6), 1.2, 1.2, 'steel'); m.box(19.4, 25.8, 0, 1.3, 13.8, 20.2, 'grey', bevel=.5, decals={'t': [('hazard', 0, .7, 1, 1)]})
        if z < 0: m.transform(t, np.diag([1., 1, -1])); [q.__setitem__('v', q['v'][::-1]) or q.__setitem__('n', q['n'][::-1]) or q.__setitem__('uv', q['uv'][::-1]) for q in m.quads[t:]]
    m.mirror(s)
    m.bone('nozzle', (0, 1, 0)); m.ring('y', (0, .15, 0), 7.5, 10.5, .8, 18, 'dark', sign=-1); m.disc('y', (0, .3, 0), 7.6, 14, 'hot', sign=-1)
    # ---- spine with the reactor, stays upright behind the suit
    m.bone('core', (0, 0, -16)); m.taper(2.4, 63, (-6, 6, -20.5, -15), (-4.5, 4.5, -20, -15.5), 'dark', decals={'f': [('vent', .2, .1, .8, .3, 7), ('vent', .2, .55, .8, .72, 6)], 'k': [('h', .3), ('h', .6)]})
    for x in (-4.4, 4.4): m.cyl('y', (x, 4, -14.6), .9, .9, 56, 8, 'copper'); m.box(x - 1.3, x + 1.3, 22, 24, -15.8, -13.4, 'steel', bevel=.3); m.box(x - 1.3, x + 1.3, 46, 48, -15.8, -13.4, 'steel', bevel=.3)
    m.box(-2, 2, 30, 44, -15.2, -14.2, 'grey', bevel=.3); m.box(-1.2, 1.2, 31, 43, -14.3, -13.9, 'glow')
    m.cyl('y', (0, 63, -15), 6.5, 5.5, 6, 14, 'plate', cap0='dark'); m.cyl('y', (0, 69, -15), 5.5, 2, 5.5, 14, 'redp', cap1='dark'); m.ring('y', (0, 69.3, -15), 5.2, 6.2, .8, 18, 'glow'); m.cyl('y', (0, 74, -15), .5, .3, 6, 6, 'steel', cap1='amber')
    # ---- left half; the right one is its mirror image
    s = m.mark(); m.bone('shell_left', (12, 0, -20)); plan = [(.35, 21), (12.5, 19.6), (20.5, 10.5), (20.5, -10.5), (12.5, -19.6), (6.8, -20.6)]
    def skin(y0, k0, y1, k1, thick, mat, faces=range(5), **k):
        for i in faces:
            a, b = plan[i], plan[i + 1]; P = lambda p, k, y: (max(.35, p[0] * k), y, p[1] * k)
            m.plate([P(a, k0, y0), P(b, k0, y0), P(b, k1, y1), P(a, k1, y1)], thick, mat, **k)
    skin(5, .86, 70, .80, .8, 'inner', range(5), decals={'k': [('h', .25), ('h', .5), ('h', .75), ('v', .5), ('vent', .15, .28, .45, .46, 6), ('vent', .55, .54, .85, .72, 6)]})
    skin(4, .90, 15.4, 1.0, 1.6, 'plate', bevel=.35, decals={'f': [('h', .5), ('rivets', 4, 2, 2)]})
    skin(16.2, 1.04, 39.4, 1.08, 2.2, 'redp', bevel=.5, decals={'f': [('h', .33), ('v', .5)]})
    skin(40.4, 1.0, 45, 1.0, 1.4, 'dark', decals={'f': [('vent', .08, .2, .92, .8, 9)]})
    skin(46, 1.08, 60.6, 1.02, 2.2, 'redp', bevel=.5, decals={'f': [('h', .6)]})
    skin(61.4, .98, 72.5, .60, 1.8, 'plate', bevel=.35, decals={'f': [('h', .5)]})
    skin(73.2, .62, 80, .2, 1.4, 'redp', bevel=.3)
    for y in (15.7, 45.4, 61): skin(y - .5, 1.06 if y < 60 else 1.02, y + .5, 1.06 if y < 60 else 1.02, .8, 'gold', (0, 1, 2, 3, 4))
    m.box(.3, 1.5, 6, 70, 17.4, 18.6, 'dark'); m.box(.3, .9, 20, 36, 21.6, 22.8, 'amber')                        # seam and position light on the front
    m.box(2.2, 7.4, 26, 31, 22, 22.9, 'white', bevel=.2, decals={'f': [('rect', .15, .2, .85, .36, 'dark'), ('rect', .15, .5, .6, .66, 'dark')]})
    for x, z, a in ((21.6, 0, 1.), (9.5, 21, .62), (9.5, -21, .62)):                                                   # engines: one big at the side, small ones front and back
        m.taper(21, 40, (x - 5 * a, x + 6.4 * a, z - 6 * a, z + 6 * a), (x - 4.4 * a, x + 4.4 * a, z - 4.6 * a, z + 4.6 * a), 'grey', bevel=.8, decals={'r': [('h', .35), ('vent', .2, .5, .8, .8, 5)], 'f': [('h', .35)]})
        m.taper(40, 49 if a == 1 else 45, (x - 4.4 * a, x + 4.4 * a, z - 4.6 * a, z + 4.6 * a), (x - 3.4 * a, x + 1.6 * a, z - 2.4 * a, z + 2.4 * a), 'redp', bevel=.6)
        c = (x + .7 * a, 0, z); m.cyl('y', (c[0], 13.5 if a == 1 else 17, c[2]), 5.6 * a, 3.6 * a, 7.5 if a == 1 else 4, 14, 'dark'); m.ring('y', (c[0], 13.4 if a == 1 else 16.9, c[2]), 4.7 * a, 5.9 * a, .8, 16, 'steel', sign=-1); m.disc('y', (c[0], 14.6 if a == 1 else 17.6, c[2]), 4.9 * a, 12, 'hot', sign=-1)
    for z in (-7.5, 7.5): m.cyl('y', (21.8, 47, z), 1.1, 1.1, 12, 8, 'steel', cap1='dark')
    m.mirror(s)
    return m


def starship():
    """Peregrine starfighter, drawn after the bird: beak, hunched shoulders, wings that fold on the ground, spread in flight and sweep back in a dive.
    Origin between the landing gear, +z = nose, 'left' = +x. Five seats: pilot (0, 34), then (+-10, 10) and (+-10, -12)."""
    import numpy as np
    m = Mesh('starship', mats(hull=Mat((190, 187, 178), gloss=.30, noise=.035, brush=.03, wear=.055, wearc=(112, 108, 100)), belly=Mat((70, 72, 78), gloss=.3, noise=.04, wear=.04, wearc=(108, 106, 102)), paint=Mat((206, 98, 28), gloss=.35, noise=.035, wear=.075, wearc=(176, 170, 158)), trim=Mat((44, 47, 54), gloss=.4, hi=.4, wear=.02), gun=Mat((74, 78, 86), gloss=.7, brush=.08),
                              seat=Mat((30, 31, 36), gloss=.12, hi=.5), pad=Mat((150, 78, 34), gloss=.15), scorch=Mat((58, 52, 48), gloss=.15, noise=.08), pane=Mat((112, 176, 196), gloss=.95, glass=38, noise=0, brush=0, grad=0), screen=Mat((84, 200, 240), glow=True), drive=Mat((255, 255, 255), glow=True), hot=Mat((255, 255, 255), glow=True), port=Mat((255, 50, 40), glow=True), board=Mat((60, 255, 110), glow=True), lamp=Mat((255, 255, 255), glow=True)), density=2, space='block'); m.bone('frame')
    rnd = np.random.default_rng(77)

    def loft(a, b, mat, skip='', **k):
        """hull piece between two cross-sections (z, half width below, half width above, y below, y above)"""
        m.hexa([(-a[1], a[3], a[0]), (a[1], a[3], a[0]), (-a[2], a[4], a[0]), (a[2], a[4], a[0]), (-b[1], b[3], b[0]), (b[1], b[3], b[0]), (-b[2], b[4], b[0]), (b[2], b[4], b[0])], mat, skip=skip, **k)

    def wall(z0, z1, lo0, lo1, hi0, hi1, thick, mat, **k):
        """left side piece: lo/hi = (x, y) of its outside at the lower and upper edge, for either end; mirrored by the caller"""
        m.hexa([(lo0[0] - thick, lo0[1], z0), (lo0[0], lo0[1], z0), (hi0[0] - thick, hi0[1], z0), (hi0[0], hi0[1], z0), (lo1[0] - thick, lo1[1], z1), (lo1[0], lo1[1], z1), (hi1[0] - thick, hi1[1], z1), (hi1[0], hi1[1], z1)], mat, **k)

    def flat(x0, x1, za0, zb0, za1, zb1, lo0, hi0, lo1, hi1, mat, **k):
        """wing-like piece from x0 (chord za0..zb0, height lo0..hi0) to x1"""
        m.hexa([(x0, lo0, za0), (x1, lo1, za1), (x0, hi0, za0), (x1, hi1, za1), (x0, lo0, zb0), (x1, lo1, zb1), (x0, hi0, zb0), (x1, hi1, zb1)], mat, **k)

    def clutter(x0, x1, z0, z1, y, n, high=2.2, on=None):
        """small machinery on a deck; {on} gives the height of the deck at (x, z)"""
        for _ in range(n):
            w, d, h = rnd.uniform(1, 4.2), rnd.uniform(1.2, 6), rnd.uniform(.6, high); x, z = rnd.uniform(x0, max(x0, x1 - w)), rnd.uniform(z0, max(z0, z1 - d)); f = on(x + w / 2, z + d / 2) if on else y
            m.box(x, min(x1, x + w), f - 1.2, f + h, z, min(z1, z + d), ('trim', 'grey', 'gun', 'steel', 'dark')[int(rnd.integers(5))], skip='b', decals={'t': [('vent', .15, .15, .85, .85, 3)]} if d > 4 else None)
    # ---- lower hull: a flat arrow head
    loft((-74, 17, 27, 15, 21), (-22, 21, 31, 10.5, 21), 'belly', bevel=.8, decals={'b': [('h', i / 5) for i in range(1, 5)] + [('v', .3), ('v', .7), ('vent', .4, .3, .6, .7, 9)], 'k': [('h', .5), ('v', .5)]})
    loft((-22, 21, 31, 10.5, 21), (58, 14, 25, 12, 21), 'belly', bevel=.8, decals={'b': [('h', i / 7) for i in range(1, 7)] + [('v', .3), ('v', .7), ('vent', .38, .1, .62, .2, 9), ('rect', .30, .55, .34, .9, 'paint'), ('rect', .66, .55, .70, .9, 'paint')]})
    loft((58, 14, 25, 12, 21), (98, 5, 9, 17, 21.4), 'belly', bevel=.6, decals={'b': [('h', .33), ('h', .66), ('v', .5)]}); loft((98, 5, 9, 17, 21.4), (113, 1.6, 2.8, 20, 21.8), 'trim', bevel=.4)
    # ---- shoulders between the edge of the arrow and the cabin
    s = m.mark()
    deck = {-74: (15, 29, 28), -22: (21, 29.5, 31.6), 22: (20.4, 29, 28.6), 58: (16, 28, 25.6), 98: (3, 24, 9.4)}
    for z0, z1, d in ((-22, 22, [('v', .3), ('v', .62), ('h', .5), ('rect', .64, .0, .74, 1, 'paint'), ('rect', .78, .0, .82, 1, 'paint')]), (22, 58, [('v', .35), ('v', .7), ('h', .5), ('dots', .74, .2, .95, .8, 5, 4, (96, 94, 90))]), (58, 98, [('v', .4), ('h', .5)])):
        a, b = deck[z0], deck[z1]; m.hexa([(a[0], 20.6, z0), (a[2], 20.6, z0), (a[0], a[1], z0), (a[2], 22, z0), (b[0], 20.6, z1), (b[2], 20.6, z1), (b[0], b[1], z1), (b[2], 22, z1)], 'hull', bevel=.6, decals={'t': d, 'r': [('h', .5)]})
        m.hexa([(a[2] - 1.4, 21.0, z0 + .2), (a[2] + .7, 21.0, z0 + .2), (a[2] - 1.4, 22.7, z0 + .2), (a[2] + .3, 22.7, z0 + .2), (b[2] - 1.4, 21.0, z1 - .2), (b[2] + .7, 21.0, z1 - .2), (b[2] - 1.4, 22.7, z1 - .2), (b[2] + .3, 22.7, z1 - .2)], 'trim' if z0 != 22 else 'paint', bevel=.25)
    m.cyl('z', (24.5, 27.0, -20), .7, .7, 34, 8, 'copper'); m.cyl('z', (26.2, 26.0, -20), .5, .5, 46, 8, 'gun'); clutter(24, 29, -20, 8, 25.2, 9, 1.4)
    # ---- beak
    m.mirror(s)
    loft((58, 17.6, 14.6, 20.4, 36.5), (82, 10.6, 7.4, 21, 30.6), 'hull', bevel=.8, decals={'t': [('v', .5), ('h', .3), ('h', .78), ('rect', .08, .3, .92, .78, 'paint')], 'r': [('v', .5), ('h', .4), ('vent', .12, .5, .42, .85, 5)], 'l': [('v', .5), ('h', .4), ('vent', .58, .5, .88, .85, 5)]})
    loft((82, 10.6, 7.4, 21, 30.6), (102, 4.6, 2.8, 21.4, 25.8), 'paint', bevel=.6, decals={'t': [('v', .5), ('h', .5)], 'r': [('v', .5)], 'l': [('v', .5)]}); loft((102, 4.6, 2.8, 21.4, 25.8), (118, 1.0, .7, 21.6, 22.8), 'trim', bevel=.3)
    s = m.mark(); m.cyl('z', (7.4, 23.4, 80), 1.5, 1.2, 24, 10, 'gun', cap1='black'); m.ring('z', (7.4, 23.4, 104.4), .7, 1.6, 2.2, 10, 'steel'); m.box(5.6, 9.2, 22, 25.2, 74, 84, 'trim', bevel=.4); m.box(11.8, 13.4, 24.4, 27.4, 64, 74, 'dark', bevel=.3, decals={'r': [('vent', .1, .15, .9, .85, 4)]}); m.mirror(s)
    m.box(-.7, .7, 31, 37.8, 60, 80, 'trim', bevel=.3); m.cyl('y', (0, 14.4, 76), 3.0, 2.4, 1.8, 12, 'steel', cap0='lamp'); m.cyl('z', (0, 13.4, 60), 2.2, 1.6, 9, 10, 'dark', cap1='screen')
    # ---- cabin: floor, sides that are hollow, bulkheads
    m.box(-19, 19, 19.6, 20.2, -22, 57, 'trim', skip='b', decals={'t': [('dots', .02, .02, .98, .98, 22, 44, (64, 68, 78))] + [('h', i / 6) for i in range(1, 6)]}); m.box(-1.6, 1.6, 20.2, 20.5, -20, 24, 'grey', skip='b')
    s = m.mark()
    wall(-22, 10, (23, 20.4), (23, 20.4), (21.4, 36.5), (21.2, 36.5), 3, 'hull', bevel=.7, decals={'r': [('v', .33), ('v', .72), ('h', .62), ('rect', .4, .68, .66, .92, 'paint')], 'l': [('h', .5), ('v', .5)]})
    wall(10.2, 57.8, (23, 20.4), (17.6, 20.4), (21.2, 36.5), (14.7, 36.5), 3, 'hull', bevel=.7, decals={'r': [('v', .25), ('v', .62), ('h', .62), ('rect', .66, .66, .7, .94, 'paint'), ('rect', .73, .66, .77, .94, 'paint'), ('rect', .80, .66, .84, .94, 'paint')], 'l': [('h', .5), ('v', .33), ('v', .66)]})
    wall(-21, 56, (18.4, 34.2), (12.2, 34.2), (18.3, 34.9), (12.1, 34.9), .5, 'glow'); wall(-20, 40, (18.6, 21.4), (15.6, 21.4), (18.4, 32.6), (15.2, 32.6), .5, 'grey', decals={'l': [('v', i / 6) for i in range(1, 6)] + [('h', .5)]})
    wall(-22, 57.8, (22.0, 36.0), (15.4, 36.0), (21.0, 38.2), (14.4, 38.2), 3.8, 'trim', bevel=.3)
    for z in (-14, 0, 14, 28, 42): k = (z + 22) / 79.8; m.box(21.4 - 6.6 * max(0, (z - 10) / 48), 22.9 - 6.6 * max(0, (z - 10) / 48), 35.0, 37.4, z, z + 3, 'gun', bevel=.25)
    m.mirror(s); m.box(-19, 19, 20, 52, -24, -21.6, 'trim', decals={'f': [('h', .3), ('h', .62), ('v', .5), ('vent', .3, .7, .7, .85, 6)]}); m.box(-6, 6, 22, 46, -21.8, -21, 'grey', bevel=.4, decals={'f': [('v', .5), ('rect', .3, .55, .7, .8, 'dark')]}); m.box(-7, 7, 47, 48, -21.7, -20.8, 'glow')
    # ---- instrument panel, seen by the pilot
    m.hexa([(-12.4, 20, 50), (12.4, 20, 50), (-14, 36.6, 47.6), (14, 36.6, 47.6), (-14, 20, 58), (14, 20, 58), (-14.2, 37.8, 58), (14.2, 37.8, 58)], 'trim', bevel=.5); m.hexa([(-14.4, 36.4, 46.6), (14.4, 36.4, 46.6), (-14.2, 37.6, 46.8), (14.2, 37.6, 46.8), (-14.4, 37.4, 58), (14.4, 37.4, 58), (-13.6, 38.6, 58), (13.6, 38.6, 58)], 'dark', bevel=.3)
    for x, w, y0, y1 in ((-9.4, 3.6, 28.6, 35.4), (0, 4.6, 27.6, 35.6), (9.4, 3.6, 28.6, 35.4)): m.box(x - w - .5, x + w + .5, y0 - .5, y1 + .5, 47.2, 49.6, 'black', bevel=.25); m.box(x - w, x + w, y0, y1, 47.0, 47.4, 'screen', skip='tblrf', decals={'k': [('h', .3), ('h', .62), ('dots', .1, .08, .9, .26, 9, 2, (12, 50, 70)), ('rect', .12, .4, .55, .56, (16, 70, 96)), ('v', .7)]})
    for x in (-12.6, -5.6, 5.6, 12.6): m.box(x - .5, x + .5, 25, 26.2, 47.7, 49.4, 'amber')
    for x in (-4, 4): m.cyl('y', (x, 38.4, 53), .5, .4, 2.0, 6, 'steel'); m.box(-5, 5, 40.2, 40.5, 52.8, 53.2, 'steel')
    s = m.mark(); m.box(9.6, 13.6, 20, 28.4, 29, 45, 'trim', bevel=.4, decals={'t': [('dots', .15, .5, .85, .9, 3, 6, (90, 220, 255))]}); m.box(11.2, 12.2, 28.2, 32.4, 38.4, 39.8, 'steel', bevel=.2); m.box(10.9, 12.5, 32.2, 34.4, 38.0, 40.2, 'paint', bevel=.3); m.box(10.4, 12.8, 28.3, 28.6, 31, 34.6, 'screen'); m.mirror(s)
    # ---- seats
    def seat(x, z):
        m.box(x - 6, x + 6, 20.2, 22.4, z - 3, z + 6, 'trim', bevel=.4); m.box(x - 6.4, x + 6.4, 22.4, 25.6, z - 4.6, z + 8, 'seat', bevel=.7); m.box(x - 4, x + 4, 25.3, 26.0, z - 3, z + 7.4, 'pad', bevel=.25, decals={'t': [('v', .5), ('h', .5)]})
        m.hexa([(x - 6.4, 24.6, z - 8), (x + 6.4, 24.6, z - 8), (x - 5.6, 41, z - 9.4), (x + 5.6, 41, z - 9.4), (x - 6.4, 24.6, z - 4.4), (x + 6.4, 24.6, z - 4.4), (x - 5.6, 41, z - 5.8), (x + 5.6, 41, z - 5.8)], 'seat', bevel=.7, decals={'k': [('h', .5), ('vent', .2, .15, .8, .4, 4)]}); m.box(x - 3.6, x + 3.6, 28, 39.6, z - 5.4, z - 4.6, 'pad', bevel=.25, decals={'f': [('h', .33), ('h', .66)]}); m.box(x - 3.4, x + 3.4, 41.4, 46.4, z - 9.2, z - 6.4, 'seat', bevel=.6); m.box(x - 2.2, x + 2.2, 42.4, 45.4, z - 6.6, z - 6.0, 'pad', bevel=.2)
    for x, z in ((0, 34), (10, 10), (-10, 10), (10, -12), (-10, -12)): seat(x, z)
    # ---- hunched back: reactor deck with open machinery between the engines
    loft((-46, 17, 13, 20.6, 47), (-22, 21, 15, 20.4, 54), 'hull', bevel=.9, decals={'t': [('v', .5), ('h', .5)], 'r': [('h', .45)], 'l': [('h', .45)]}); loft((-80, 13, 8, 20.8, 36), (-46, 17, 13, 20.6, 47), 'belly', bevel=.9, decals={'t': [('h', i / 5) for i in range(1, 5)], 'k': [('h', .4), ('vent', .15, .5, .85, .9, 5), ('vent', .15, .08, .85, .34, 4)]})
    loft((-46, 5.6, 3.6, 46, 50.6), (-21, 6.6, 4.4, 53, 58), 'paint', bevel=.6, decals={'t': [('h', .5), ('v', .5)]}); loft((-50, 4.4, 2.8, 44, 49), (-44, 5.6, 3.6, 46, 50.6), 'trim', bevel=.4)
    slope = lambda x, z: 47 + (z + 46) * (11 / 34)
    clutter(-8, 8, -78, -50, 0, 22, 2.6, slope)
    for i, z in enumerate((-54, -60, -66, -72)): f = slope(0, z); m.box(-6.4 + i * .5, 6.4 - i * .5, f - 1, f + 2.6, z, z + 1.6, 'gun', bevel=.3); m.box(-3 + i * .3, 3 - i * .3, f + 1.6, f + 2.9, z + .4, z + 1.2, 'glow')
    s = m.mark(); m.cyl('z', (9.6, 41, -76), 1.1, 1.1, 40, 8, 'copper'); m.transform(s, np.eye(3)); m.cyl('z', (11.6, 38, -76), .8, .8, 40, 8, 'steel'); m.mirror(s)
    # ---- tail feathers
    s = m.mark()
    for i, (ang, long) in enumerate(((3, 33), (15, 29), (27, 23))):
        t = m.mark(); m.hexa([(-3.6, -.5, -long), (3.0, -.5, -long + 3), (-3.6, .5, -long), (3.0, .5, -long + 3), (-4.6, -.8, 2), (4.6, -.8, 2), (-4.6, .8, 2), (4.6, .8, 2)], ('hull', 'paint', 'hull')[i], bevel=.3, decals={'t': [('v', .5), ('h', .3), ('rect', 0, 0, 1, .14, 'scorch')], 'b': [('v', .5)]}); m.transform(t, rot('y', -ang), (4.4 + i * 3.4, 24.4 - i * 1.3, -76 + i * 2))
    m.mirror(s)
    # ---- main engines on the shoulders, half open
    E = 27; H = 37; s = m.mark()
    m.ring('z', (E, H, -21.6), 7.6, 10.6, 4, 18, 'paint', chamfer=.9); m.disc('z', (E, H, -25), 8, 16, 'black'); m.cyl('z', (E, H, -25), 2.8, .6, 4.6, 12, 'steel')
    for i in range(12): t = m.mark(); m.box(-.5, .5, 2.4, 7.9, -24.8, -24.2, 'gun'); m.transform(t, rot('z', i * 30), (E, H, 0))
    m.cyl('z', (E, H, -40), 10.8, 10.6, 15, 18, 'hull'); m.ring('z', (E, H, -40), 7.4, 10.8, .8, 18, 'trim', sign=-1); m.cyl('z', (E, H, -62), 7.8, 7.8, 22, 16, 'dark')
    for z in (-45, -50, -55): m.cyl('z', (E, H, z), 8.8, 8.8, 1.6, 16, 'gun', cap0='gun', cap1='gun')
    for i in range(10):
        t = m.mark(); g = i % 5; m.cyl('z', (0, 8.9, -61), .9 if g % 2 else .6, .9 if g % 2 else .6, 21, 6, ('copper', 'steel', 'rubber', 'gun', 'copper')[g])
        if g in (1, 3): m.box(-1.7, 1.7, 7.6, 10.4, -58 + g * 2, -52 + g * 2, ('grey', 'trim')[g // 2], bevel=.3, decals={'t': [('vent', .2, .2, .8, .8, 3)]})
        m.transform(t, rot('z', i * 36 + 10), (E, H, 0))
    m.box(E - 2.4, E + 2.4, H + 7.4, H + 11.6, -62, -40, 'hull', bevel=.6, decals={'t': [('h', .5), ('rect', .3, .1, .7, .9, 'paint')]}); m.box(E + 8, E + 11.6, H - 3, H + 3, -62, -40, 'hull', bevel=.6, decals={'r': [('v', .3), ('v', .7), ('rect', .32, .2, .66, .8, 'paint')]})
    m.cyl('z', (E, H, -78), 10.2, 11, 16, 18, 'hull'); m.ring('z', (E, H, -61.6), 7.6, 11, .8, 18, 'trim'); m.cyl('z', (E, H, -73.6), 10.9, 10.9, 2, 18, 'paint')
    for i in range(12): t = m.mark(); m.hexa([(-2.0, 6.9, -92), (2.0, 6.9, -92), (-2.2, 7.9, -92), (2.2, 7.9, -92), (-2.6, 9.0, -77), (2.6, 9.0, -77), (-2.8, 10.4, -77), (2.8, 10.4, -77)], 'scorch' if i % 2 else 'trim', bevel=.25, decals={'t': [('v', .5), ('h', .5)]}); m.transform(t, rot('z', i * 30), (E, H, 0))
    m.cyl('z', (E, H, -80), 8.6, 8.6, 3, 16, 'black', cap0='black'); m.mirror(s)
    m.bone('drive', (0, H, -82), 'frame')
    for x in (E, -E): m.ring('z', (x, H, -81.4), 3.6, 7.6, .4, 18, 'drive', sign=-1); m.disc('z', (x, H, -81.8), 2.6, 12, 'drive', sign=-1)
    m.at('frame'); s = m.mark(); m.cyl('z', (E, H, -88), .5, 2.6, 7, 10, 'scorch'); m.mirror(s)
    # ---- fins on the engines
    s = m.mark()
    m.hexa([(29.2, 46, -86), (31.6, 45.4, -86), (46.4, 72, -106), (47.6, 71.4, -106), (29.2, 47, -48), (31.6, 46.4, -48), (46.4, 72, -92), (47.6, 71.4, -92)], 'hull', bevel=.4, decals={'r': [('h', .33), ('h', .72), ('v', .3), ('rect', 0, .74, 1, 1, 'paint'), ('rect', 0, .64, 1, .68, 'paint')], 'l': [('h', .33), ('h', .72), ('v', .3), ('rect', 0, .74, 1, 1, 'paint'), ('rect', 0, .64, 1, .68, 'paint')]}); m.hexa([(28.6, 46, -92), (31.8, 45, -92), (39, 58, -102), (41, 57, -102), (28.6, 46.4, -84), (31.8, 45.4, -84), (39, 58, -94), (41, 57, -94)], 'trim', bevel=.4); m.box(28, 33, 45, 48.6, -84, -52, 'trim', bevel=.6)
    m.mirror(s); m.bone('beacons', (0, 73, -100), 'frame'); m.box(45.8, 48.2, 71.6, 73.2, -106.6, -98, 'port'); m.box(-48.2, -45.8, 71.6, 73.2, -106.6, -98, 'board'); m.at('frame')
    # ---- shoulder spars, booms and long guns
    s = m.mark()
    flat(27, 56, -4, 36, -6, 14, 20, 26, 20.4, 25.8, 'hull', bevel=.7, decals={'t': [('v', .3), ('v', .7), ('h', .4), ('rect', .34, .0, .42, 1, 'paint')], 'b': [('v', .5), ('h', .5)]}); flat(28, 56, 34, 39, 12, 16, 21, 25, 21.4, 24.8, 'trim', bevel=.4); clutter(30, 50, -4, 6, 26, 8, 1.6)
    m.box(53.6, 62, 19, 27, -48, 14, 'hull', bevel=.9, decals={'t': [('h', .3), ('h', .75), ('v', .5), ('rect', 0, .76, 1, .84, 'paint')], 'r': [('v', .3), ('v', .8)], 'b': [('h', .5)], 'k': [('vent', .15, .2, .85, .8, 4)]}); m.box(55, 60.6, 26.6, 28.6, -40, -4, 'trim', bevel=.4, decals={'t': [('vent', .2, .05, .8, .95, 14)]})
    m.cyl('z', (57.8, 23, 13), 3.2, 2.8, 12, 12, 'gun', cap1='trim'); m.bone('gun_left', (57.8, 23, 25), 'frame'); m.cyl('z', (57.8, 23, 19), 1.7, 1.5, 50, 10, 'steel')
    for z in (28, 31, 34, 37): m.cyl('z', (57.8, 23, z), 2.4, 2.4, 1.3, 10, 'trim', cap0='trim', cap1='trim')
    m.cyl('z', (57.8, 23, 66), 2.3, 2.3, 8, 10, 'gun', cap0='gun'); m.ring('z', (57.8, 23, 74.4), 1.1, 2.4, 1.2, 10, 'trim'); m.disc('z', (57.8, 23, 73.4), 1.2, 8, 'black'); m.cyl('z', (57.8, 20.2, 13), .9, .8, 34, 8, 'gun', cap1='black'); m.box(56.9, 58.7, 20.4, 22.6, 44, 46, 'trim')
    m.mirror(s); m.at('frame')
    # ---- lift engines between hull and boom, tilting about their axle; nozzles towards -z in forward flight
    for n, x in (('left', 44), ('right', -44)):
        m.bone('nacelle_' + n, (x, 23, -22)); m.cyl('x', (x - 11, 23, -22), 1.8, 1.8, 22, 10, 'steel'); m.cyl('z', (x, 23, -31), 6.8, 7.8, 9, 16, 'hull'); m.cyl('z', (x, 23, -22), 7.8, 7.8, 6, 16, 'trim'); m.cyl('z', (x, 23, -16), 7.8, 7.0, 6, 16, 'paint'); m.ring('z', (x, 23, -9.6), 5.2, 7.1, 1.2, 16, 'steel', chamfer=.4); m.disc('z', (x, 23, -12), 5.6, 14, 'black'); m.cyl('z', (x, 23, -12), 1.7, .4, 3.4, 10, 'steel')
        for i in range(8): t = m.mark(); m.box(-.4, .4, 1.5, 5.5, -11.8, -11.2, 'gun'); m.transform(t, rot('z', i * 45), (x, 23, 0))
        for i in range(8): t = m.mark(); m.hexa([(-1.8, 4.9, -37), (1.8, 4.9, -37), (-1.9, 5.7, -37), (1.9, 5.7, -37), (-2.3, 6, -30), (2.3, 6, -30), (-2.5, 7.2, -30), (2.5, 7.2, -30)], 'scorch' if i % 2 else 'trim', bevel=.2); m.transform(t, rot('z', i * 45), (x, 23, 0))
        m.cyl('z', (x, 23, -33), 5.9, 5.9, 2, 14, 'black', cap0='black'); m.bone('hot_' + n, (x, 23, -33.6), 'nacelle_' + n); m.disc('z', (x, 23, -33.6), 4.8, 14, 'hot', sign=-1); m.at('nacelle_' + n)
    # ---- the wings: two joints, a leading edge that bends like a falcon's, and feathers of armour behind it
    m.at('frame'); s = m.mark(); m.bone('wing_left', (62, 23, -20), 'frame')
    m.cyl('z', (62.4, 23, -42), 3.4, 3.4, 46, 12, 'gun', cap0='trim', cap1='trim')
    flat(62, 84, -40, 6, -36, 14, 21.4, 25.0, 25.2, 27.8, 'hull', bevel=.6, decals={'t': [('v', .33), ('v', .72), ('h', .35), ('h', .7), ('rect', .36, .02, .5, .98, 'paint'), ('rect', .55, .02, .6, .98, 'paint')], 'b': [('v', .5), ('h', .5)]})
    flat(84, 112, -36, 14, -50, -42, 25.2, 27.8, 22.0, 23.0, 'hull', bevel=.5, decals={'t': [('v', .3), ('v', .62), ('h', .5), ('rect', .64, 0, 1, 1, 'paint')], 'b': [('v', .5), ('h', .5)]})
    flat(63, 84.4, 4, 9, 12, 17.4, 22.2, 24.4, 25.8, 27.2, 'trim', bevel=.4); flat(84.4, 113, 12, 17.4, -44, -40, 25.8, 27.2, 22.0, 23.2, 'trim', bevel=.35)
    m.cyl('z', (84, 26.4, -38), 2.6, 2.2, 50, 10, 'gun', cap0='trim', cap1='trim'); m.box(83.4, 84.6, 28.4, 29.4, -20, 4, 'glow')
    for i in range(7):
        x = 66 + i * 6.6; k = max(0, (x - 84) / 28); z = -40 + 4 * min(1, (x - 62) / 22) - 13 * k; y = 23.4 + 3.2 * min(1, (x - 62) / 22) - 4.0 * k; long = 20 - i * 1.1
        t = m.mark(); m.hexa([(-3.0, -.45, -long), (2.4, -.45, -long + 3.4), (-3.0, .45, -long), (2.4, .45, -long + 3.4), (-4.2, -.7, 5), (4.2, -.7, 5), (-4.2, .7, 5), (4.2, .7, 5)], 'trim' if i % 2 else 'hull', bevel=.25, decals={'t': [('v', .5), ('h', .4)] + ([] if i % 2 else [('rect', 0, 0, 1, .2, 'paint')])}); m.transform(t, rot('y', -3 - i * 3.2), (x, y + (.5 if i % 2 else -.5), z))
    clutter(65, 76, -34, -4, 25.8, 7, 1.0); m.mirror(s); m.at('wing_left'); m.box(110.6, 113.4, 22, 23.6, -51, -40, 'port'); m.at('wing_right'); m.box(-113.4, -110.6, 22, 23.6, -51, -40, 'board'); m.at('frame')
    # ---- landing gear
    for n, x, z in (('front', 0, 62), ('left', 17.5, -36), ('right', -17.5, -36)):
        m.bone('gear_' + n, (x, 14.6, z)); m.cyl('y', (x, 7, z), 2.0, 2.0, 9, 10, 'steel'); m.cyl('y', (x, 1.6, z), 1.3, 1.3, 7, 10, 'grey'); m.box(x - 2.8, x + 2.8, 6.4, 8.8, z - 2.8, z + 2.8, 'trim', bevel=.4); m.box(x - 5, x + 5, 0, 1.8, z - 6.6, z + 6.6, 'trim', bevel=.5, decals={'t': [('hazard', 0, .82, 1, 1), ('hazard', 0, 0, 1, .18)]}); m.box(x - 3, x + 3, 1.6, 2.8, z - 3.4, z + 3.4, 'gun', bevel=.3)
        s = m.mark(); beam(m, (x, 12.6, z - 5.4), (x, 4.6, z), 1.1, 1.1, 'gun')
    # ---- canopy: heavy frame with panes, armoured behind the crew, hinged at the back
    m.bone('canopy', (0, 51, -20)); q = {-20: (17.6, 38, 11.6, 54), -6: (18.1, 38, 11.9, 54.7), 8: (18.6, 38, 12.2, 55.4), 34: (17.0, 38, 11.0, 53.6), 57: (14.0, 38, 6.0, 39.4)}
    s = m.mark()
    for z0, z1 in ((-20, -6), (-6, 8), (8, 34), (34, 57)):
        a, b = q[z0], q[z1]
        if z0 == -20: m.plate([(b[0], b[1], z1), (a[0], a[1], z0), (a[2], a[3], z0), (b[2], b[3], z1)], .9, 'hull', bevel=.3, decals={'f': [('h', .5), ('rect', .3, .1, .55, .9, 'paint')]})
        else: m.plate([(b[0], b[1], z1), (a[0], a[1], z0), (a[2], a[3], z0), (b[2], b[3], z1)], .45, 'pane')
        beam(m, (a[2], a[3], z0), (b[2], b[3], z1), 2.2, 2.2, 'trim', bevel=.3); beam(m, (a[0] - .2, a[1] + .5, z0), (b[0] - .2, b[1] + .5, z1), 1.9, 1.9, 'trim', bevel=.3)
    for z in (-20, -6, 8, 34): a = q[z]; beam(m, (a[0], a[1], z), (a[2], a[3], z), 2.0 if z != 34 else 1.5, 2.0, 'trim', bevel=.25)
    a, b = q[8], q[34]; beam(m, (a[0] - .3, 45, 8), (b[0] - .6, 45, 34), .9, .9, 'gun')
    m.mirror(s)
    for z0, z1 in ((-20, 8), (8, 34), (34, 57)):
        a, b = q[z0], q[z1]; r = [(-b[2], b[3], z1), (b[2], b[3], z1), (a[2], a[3], z0), (-a[2], a[3], z0)]
        if z0 == -20: m.plate(r, 1.1, 'hull', bevel=.4, decals={'f': [('v', .5), ('h', .5), ('rect', .1, .15, .22, .85, 'paint'), ('rect', .78, .15, .9, .85, 'paint'), ('vent', .36, .55, .64, .85, 4)]})
        else: m.plate(r, .45, 'pane')
    for z in (-20, 8, 34): a = q[z]; m.box(-a[2], a[2], a[3] - 1.0, a[3] + .9, z - 1, z + 1, 'trim', bevel=.25)
    m.box(-14, 14, 37.6, 39.6, 56.2, 58.6, 'trim', bevel=.3)
    return m


MACHINES = dict(forge_anvil=forge_anvil, forging_hammer=forging_hammer, orbital_pod=pod, gantry=gantry, gantry_arm=gantry_arm, gantry_cuff=gantry_cuff, gantry_spine=gantry_spine, flux_core_generator=generator, energy_storage=storage, component_fabricator=fabricator, assembly_table=table, research_computer=computer, holo_display=holo_display, charging_station=charging_station, armor_bay=armor_bay, earpiece=earpiece, mk_5_case=suitcase, micro_missile=missile, starship=starship)
PANE = Mat((150, 205, 225), gloss=.8, glass=True, noise=0, brush=0, grad=0)
_m = mats
def mats(**k): return _m(**{'pane': PANE, **k})
import bigmachines
MACHINES.update(bigmachines.MACHINES)
import robots
MACHINES.update(robots.MACHINES)
