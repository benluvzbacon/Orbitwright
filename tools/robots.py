"""The workshop robot and its dock. Block space: origin = centre of the floor, +z = front."""
import math
from meshlib import Mesh, Mat, rot


def mats(**k):
    import machines
    return machines._m(**{'paint': Mat((222, 104, 32), gloss=.45, noise=.02, wear=.10, wearc=(128, 124, 120)), 'paint2': Mat((70, 75, 84), gloss=.4, noise=.02, wear=.06, wearc=(150, 152, 158)), 'tank': Mat((196, 34, 30), gloss=.6, wear=.03),
                          'eye': Mat((255, 214, 120), glow=True), **k})


SHOULDER, UPPER, LOWER, WRIST, PALM = (0, 13.0, -1.5), 13.0, 11.5, 2.2, 8.4     # the renderer solves the joints with the same numbers


def workshop_bot():
    """an old industrial arm somebody has put on wheels"""
    m = Mesh('workshop_bot', mats(), density=3, space='block', seed=4)
    # ---- chassis: a welded tray with everything that did not fit inside bolted on
    m.bone('base'); m.box(-5.4, 5.4, 2.2, 4.4, -8, 8, 'dark', bevel=.4)
    m.box(-7, 7, 4.2, 8, -7.6, 7.6, 'paint', bevel=.7, decals={'f': [('hazard', .04, .08, .96, .42)], 'k': [('hazard', .04, .08, .96, .42)], 'r': [('v', .33), ('v', .66), ('vent', .40, .25, .60, .75, 4)], 'l': [('v', .33), ('v', .66), ('rect', .40, .25, .60, .75, 'dark')], 't': [('h', .22), ('h', .78)]})
    m.box(-7.6, 7.6, 3.4, 5.0, 7.2, 8.6, 'dark', bevel=.35); m.box(-7.6, 7.6, 3.4, 5.0, -8.6, -7.2, 'dark', bevel=.35)
    s = m.mark(); m.box(4.6, 6.6, 5.6, 7.2, 7.5, 7.9, 'black', bevel=.15)
    for z in (-5.2, 5.2): m.box(5.0, 7.3, 2.4, 3.6, z - 1, z + 1, 'steel', bevel=.25)
    m.mirror(s)
    m.cyl('y', (0, 8, -1.5), 5.6, 5.2, .9, 16, 'dark', cap1='steel')
    # extinguisher, toolbox and a coil of cable
    m.cyl('y', (4.6, 8, -5.6), 1.7, 1.7, 5.4, 10, 'tank', cap1='tank'); m.cyl('y', (4.6, 13.4, -5.6), 1.0, .6, .9, 8, 'black', cap1='steel'); m.box(4.1, 5.1, 14.0, 14.6, -6.9, -4.6, 'black', bevel=.15); m.box(3.0, 6.3, 10.4, 11.0, -7.4, -3.8, 'steel', bevel=.12)
    m.box(-6.4, -2.8, 8, 10.6, -7.2, -4.0, 'paint2', bevel=.35, decals={'k': [('h', .6)], 'l': [('h', .6)]}); m.box(-5.4, -3.8, 10.6, 11.3, -6.0, -5.2, 'steel', bevel=.15)
    m.ring('y', (-4.7, 8.5, 5.0), 1.2, 2.2, .9, 12, 'rubber'); m.ring('y', (-4.7, 9.2, 5.0), 1.3, 2.1, .6, 12, 'copper')
    m.cyl('y', (5.6, 8, 5.6), .28, .2, 7.5, 6, 'black'); m.ell((5.6, 15.8, 5.6), (.6, .6, .6), 'amber', nlat=4, nlon=8)
    m.bone('status'); s = m.mark(); m.box(4.9, 6.3, 5.9, 6.9, 7.9, 8.1, 'status'); m.mirror(s); m.box(-3.4, 3.4, 6.4, 7.0, -7.95, -7.55, 'status'); m.box(-2.6, 2.6, 6.3, 6.9, 7.5, 7.75, 'status')
    for n, x, z in (('wheel_fl', 1, 1), ('wheel_fr', -1, 1), ('wheel_bl', 1, -1), ('wheel_br', -1, -1)):
        m.bone(n, (6.6 * x, 2.7, 5.2 * z)); a = 5.7 if x > 0 else -7.9
        m.cyl('x', (a, 2.7, 5.2 * z), 2.7, 2.7, 2.2, 12, 'rubber', cap0='rubber', cap1='rubber'); m.cyl('x', (a - .12, 2.7, 5.2 * z), 1.5, 1.5, 2.44, 8, 'steel', cap0='steel', cap1='steel')
        for i in range(6):
            q = m.mark(); m.box(a - .02, a + 2.22, 2.45, 3.0, -.35, .35, 'black'); m.transform(q, rot('x', i * 60)); m.transform(q, rot('x', 0), (0, 2.5 if 0 else 0, 0))
            for k in m.quads[q:]:
                v = k['v']; v[:, 1] += 2.7; v[:, 2] += 5.2 * z
        for i in range(3):
            q = m.mark(); m.box(a - .3, a + 2.5, .7, 1.1, -.2, .2, 'dark'); m.transform(q, rot('x', i * 120 + 30))
            for k in m.quads[q:]:
                v = k['v']; v[:, 1] += 2.7; v[:, 2] += 5.2 * z
    # ---- turntable with the fork that carries the arm
    m.bone('turret', (0, 8.9, -1.5)); m.cyl('y', (0, 8.9, -1.5), 4.6, 4.2, 1.5, 14, 'paint', cap1='dark')
    s = m.mark(); m.hexa([(2.5, 10.2, -4.4), (4.1, 10.2, -4.4), (2.5, 14.9, -3.2), (3.8, 14.9, -3.2), (2.5, 10.2, 1.4), (4.1, 10.2, 1.4), (2.5, 14.9, .2), (3.8, 14.9, .2)], 'paint', bevel=.35); m.cyl('x', (3.7, 13, -1.5), 1.7, 1.5, .8, 10, 'dark', cap1='steel'); m.mirror(s)
    m.box(-2.2, 2.2, 10.2, 11.4, -5.0, -3.0, 'dark', bevel=.3); m.cyl('y', (0, 10.2, -5.4), .5, .5, 2.0, 6, 'rubber')
    # ---- upper arm: two cheeks with the piston between them
    m.bone('upper', SHOULDER, 'turret'); x, y, z = SHOULDER
    m.cyl('x', (-2.4, y, z), 2.0, 2.0, 4.8, 12, 'dark', cap0='steel', cap1='steel')
    m.hexa([(-2.1, y + .8, z - 1.7), (2.1, y + .8, z - 1.7), (-1.7, y + 12, z - 1.3), (1.7, y + 12, z - 1.3), (-2.1, y + .8, z + 1.6), (2.1, y + .8, z + 1.6), (-1.7, y + 12, z + 1.2), (1.7, y + 12, z + 1.2)], 'paint', bevel=.45, decals={'f': [('rect', .28, .30, .72, .78, 'black')], 'k': [('h', .25), ('h', .8)], 'r': [('hazard', 0, .74, 1, .92)], 'l': [('hazard', 0, .74, 1, .92)]})
    s = m.mark(); m.cyl('y', (1.1, y + 1.4, z - 2.5), .65, .65, 6.4, 8, 'black', cap0='dark', cap1='steel'); m.cyl('y', (1.1, y + 7.8, z - 2.5), .34, .34, 3.4, 6, 'chrome'); m.mirror(s); m.box(-1.8, 1.8, y + 10.8, y + 12.0, z - 3.1, z - 1.2, 'dark', bevel=.2)
    m.cyl('y', (0, y + 2, z + 1.9), .5, .5, 9.6, 6, 'rubber'); m.box(-.9, .9, y + 5.6, y + 6.5, z + 1.2, z + 2.6, 'steel', bevel=.15)
    # ---- fore-arm
    y += UPPER; m.bone('lower', (x, y, z), 'upper')
    m.cyl('x', (-2.3, y, z), 1.9, 1.9, 4.6, 12, 'paint2', cap0='dark', cap1='dark'); s = m.mark(); m.cyl('x', (2.2, y, z), 1.0, .8, .6, 8, 'black', cap1='steel'); m.mirror(s)
    m.hexa([(-1.7, y + .8, z - 1.5), (1.7, y + .8, z - 1.5), (-1.1, y + 9.2, z - 1.0), (1.1, y + 9.2, z - 1.0), (-1.7, y + .8, z + 1.5), (1.7, y + .8, z + 1.5), (-1.1, y + 9.2, z + 1.0), (1.1, y + 9.2, z + 1.0)], 'paint2', bevel=.4, decals={'f': [('vent', .25, .15, .75, .5, 4)], 'r': [('h', .5)], 'l': [('h', .5)]})
    m.cyl('y', (0, y + 1.4, z - 1.8), .45, .4, 8.2, 6, 'rubber'); m.box(-1.5, 1.5, y + 5.4, y + 6.6, z - 1.5, z + 1.5, 'paint', bevel=.25)
    m.cyl('y', (0, y + 9.0, z), 1.2, 1.1, 1.6, 10, 'steel'); m.cyl('y', (0, y + 10.4, z), .8, .8, 1.2, 8, 'chrome')
    # ---- wrist with the lamp it looks at things with, and three fingers
    y += LOWER; m.bone('wrist', (x, y, z), 'lower')
    m.ell((x, y, z), (1.5, 1.5, 1.5), 'dark', nlat=5, nlon=10); m.cyl('y', (0, y + 1.0, z), 1.3, 2.1, 1.2, 10, 'paint', cap0='dark'); m.cyl('y', (0, y + WRIST, z), 2.4, 2.4, 1.2, 12, 'dark', cap0='dark', cap1='black'); m.ring('y', (0, y + WRIST + 1.25, z), 1.0, 1.7, .25, 12, 'steel')
    m.box(-.7, .7, y + 1.0, y + 3.0, z - 3.3, z - 1.8, 'paint2', bevel=.2)
    m.bone('eye', (x, y, z), 'wrist'); m.disc('y', (0, y + WRIST + 1.32, z), .95, 10, 'eye')
    for i, n in enumerate('abc'):
        m.bone('claw_' + n, (x, y + WRIST + .6, z), 'wrist'); q = m.mark()
        m.box(-.8, .8, -.7, .9, 1.9, 3.3, 'steel', bevel=.25); m.hexa([(-.6, .5, 2.0), (.6, .5, 2.0), (-.5, 3.4, 3.0), (.5, 3.4, 3.0), (-.6, .5, 3.2), (.6, .5, 3.2), (-.5, 3.1, 4.0), (.5, 3.1, 4.0)], 'paint', bevel=.18)
        m.hexa([(-.5, 3.1, 3.0), (.5, 3.1, 3.0), (-.32, 6.0, 1.0), (.32, 6.0, 1.0), (-.5, 3.2, 3.9), (.5, 3.2, 3.9), (-.32, 6.2, 1.6), (.32, 6.2, 1.6)], 'dark', bevel=.15); m.box(-.34, .34, 3.6, 5.4, 1.5, 2.3, 'rubber')
        m.transform(q, rot('y', i * 120), (x, y + WRIST + .6, z))
    return m


def robot_dock():
    m = Mesh('robot_dock', mats(), density=2.5, space='block'); m.bone('frame')
    m.box(-8, 8, 0, 1.6, -8, 8, 'grey', bevel=.45, skip='b', decals={'f': [('hazard', .03, .1, .97, .9)], 'r': [('hazard', .03, .1, .97, .9)], 'l': [('hazard', .03, .1, .97, .9)], 't': [('dots', .1, .28, .9, .96, 18, 14, (74, 78, 88))]})
    s = m.mark(); m.box(5.2, 7.9, 1.5, 2.6, -4.6, 7.6, 'white', bevel=.35); m.box(5.9, 7.2, 2.6, 2.8, -3.6, 6.6, 'glow'); m.mirror(s)                # guide rails
    m.hexa([(-7, 1, -8), (7, 1, -8), (-5.8, 21, -8), (5.8, 21, -8), (-7, 1, -5.2), (7, 1, -5.2), (-5.8, 21, -5.8), (5.8, 21, -5.8)], 'white', bevel=.6, decals={'f': [('h', .18), ('h', .62), ('v', .5)], 'k': [('vent', .2, .12, .8, .45, 6), ('h', .62)]})
    m.box(-6.4, 6.4, 13.4, 14.8, -8.2, -5.1, 'paint', bevel=.3); m.box(-4.6, 4.6, 15.6, 20, -6.1, -5.55, 'black', bevel=.2); m.box(-4.1, 4.1, 16, 19.6, -5.56, -5.42, 'holo')
    m.cyl('y', (5, 21, -7), .3, .2, 4.2, 6, 'black'); s = m.mark(); m.cyl('y', (-4.2, 20.8, -7), .9, .7, .7, 8, 'dark'); m.cyl('x', (-6.9, 8, -6.6), .5, .5, 1.6, 6, 'copper'); 
    m.bone('status'); m.box(-3.6, 3.6, 21.0, 21.5, -7.4, -6.5, 'status'); m.ell((5, 25.5, -7), (.6, .6, .6), 'status', nlat=4, nlon=8); s = m.mark(); m.box(5.6, 6.2, 9, 12.6, -5.75, -5.3, 'status'); m.mirror(s)
    m.bone('plug'); m.box(-2.2, 2.2, 4.0, 8.6, -6.4, -4.9, 'paint', bevel=.3); m.cyl('z', (0, 6.3, -4.9), 1.5, 1.3, .7, 10, 'dark', cap1='steel'); s = m.mark(); m.box(.4, .9, 5.7, 6.9, -4.3, -3.5, 'copper'); m.mirror(s)
    return m


MACHINES = dict(workshop_bot=workshop_bot, robot_dock=robot_dock)
