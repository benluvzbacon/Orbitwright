"""Item icons: small sculpted models rendered to 32x32 sprites."""
import math
import numpy as np
from PIL import Image, ImageFilter
from meshlib import Mesh, Mat, render, rot

M = dict(
    rust=Mat((134, 82, 56), gloss=.3, noise=.1),
    iron=Mat((132, 134, 138), gloss=.7), dark=Mat((44, 47, 54), gloss=.4), steel=Mat((108, 114, 124), gloss=.7), ti=Mat((150, 163, 180), gloss=.95, brush=.08),
    pd=Mat((214, 206, 190), gloss=1., brush=.03), gt=Mat((222, 178, 84), gloss=.95, brush=.07), red=Mat((226, 104, 30), gloss=.6), copper=Mat((196, 112, 66), gloss=.8, brush=.12),
    glow=Mat((34, 166, 226), glow=True), core=Mat((176, 226, 246), glow=True), hot=Mat((232, 120, 30), glow=True), violet=Mat((140, 84, 230), glow=True), amber=Mat((255, 196, 96), glow=True), ivory=Mat((232, 226, 246), glow=True), crimson=Mat((160, 24, 26), gloss=.9), green=Mat((36, 92, 66), gloss=.35),
    gold=Mat((232, 190, 88), gloss=.9), black=Mat((22, 24, 29), gloss=.5), rock=Mat((112, 116, 122), gloss=.15, noise=.12), rock2=Mat((84, 86, 92), gloss=.1, noise=.12), rubber=Mat((30, 30, 34), gloss=.1),
    blue=Mat((40, 86, 150), gloss=.6), glass=Mat((120, 210, 240), gloss=1.), white=Mat((226, 230, 235), gloss=.6))


def new(n):
    m = Mesh(n, M, density=8, space='block'); m.bone('b'); return m


def ingot(n, mat):
    m = new(n)
    m.taper(3, 7.4, (1.2, 14.8, 4, 12), (2.8, 13.2, 5.6, 10.4), mat, bevel=.5)
    return m, 34, 30


def raw(n, mat):
    m = new(n); r = np.random.default_rng(len(n) * 7)
    for i in range(7):
        a = i * 2.4; d = 3.4 if i else 0
        s = m.mark(); k = r.uniform(2.2, 3.6)
        m.ell((0, 0, 0), (k, k * .85, k), 'rock' if i % 2 else 'rock2', nlat=3, nlon=6, smooth=False)
        m.transform(s, rot('y', r.uniform(0, 90)) @ rot('x', r.uniform(-30, 30)), (8 + math.cos(a) * d, 7 + r.uniform(-1.4, 2.4), 8 + math.sin(a) * d))
        s = m.mark(); m.ell((0, 0, 0), (1.9, 1.5, 1.9), mat, nlat=3, nlon=6, smooth=False)
        m.transform(s, rot('z', r.uniform(0, 90)), (8 + math.cos(a + .6) * (d + 1.4), 8.6 + r.uniform(-1, 2.6), 8 + math.sin(a + .6) * (d + 1.6)))
    return m, 30, 26


def plate(n, mat):
    m = new(n)
    m.box(.8, 15.2, 6.4, 8, .8, 15.2, mat, bevel=.7, decals={'t': [('rivets', 7, 3, 3), ('h', .5)]})
    m.box(4, 12, 8, 8.7, 4, 12, mat, bevel=.35)
    return m, 45, 48


def nanites(n):
    m = new(n); r = np.random.default_rng(5)
    for i in range(46):
        a = r.uniform(0, 6.3); d = r.uniform(0, 1) ** .6 * 6; y = (6.4 - d) * r.uniform(0, 1.25)
        s = m.mark(); k = r.uniform(.55, 1.05)
        m.cyl('y', (0, 0, 0), k, k, .7, 6, ['crimson', 'gt', 'steel', 'crimson'][i % 4], cap1='glow' if i % 5 == 0 else ['crimson', 'gt', 'steel', 'crimson'][i % 4])
        m.transform(s, rot('x', r.uniform(-35, 35)) @ rot('z', r.uniform(-35, 35)), (8 + math.cos(a) * d, 4 + y, 8 + math.sin(a) * d))
    return m, 20, 30


def servo(n, heavy=False):
    m = new(n); k = 1.25 if heavy else 1
    body = 'gt' if heavy else 'steel'
    m.cyl('x', (8 - 6 * k, 8, 8), 3.6 * k, 3.6 * k, 7 * k, 12, body, cap0='dark', cap1='dark')
    for i in range(3): m.ring('x', (8 - (4.6 - i * 2) * k, 8, 8), 3.5 * k, 4 * k, .8, 12, 'dark')
    m.cyl('x', (8 + k, 8, 8), 2.6 * k, 2.2 * k, 2.4 * k, 10, 'iron', cap1='iron')
    m.cyl('x', (8 + 3.4 * k, 8, 8), 1, 1, 3 * k, 8, 'copper', cap1='copper')
    for i in range(8):
        s = m.mark(); m.box(-.5, .5, 2.4 * k, 3.6 * k, -.7, .7, 'iron', bevel=.1); m.transform(s, rot('z', 0), (0, 0, 0)); m.transform(s, rot('x', i * 45), (8 + 5 * k, 8, 8))
    m.cyl('x', (8 + 4.4 * k, 8, 8), 2.6 * k, 2.6 * k, 1.2, 12, 'iron', cap0='iron', cap1='iron')
    m.box(8 - 4 * k, 8, 8 + 3.2 * k, 8 + 4.8 * k, 6.4, 9.6, 'dark', bevel=.3, decals={'t': [('rect', .2, .3, .8, .7, 'glow')]})
    m.box(8 - 5 * k, 8 + .4 * k, 8 - 5 * k, 8 - 3.2 * k, 5, 11, 'dark', bevel=.3)
    return m, 28, 24


def piston(n):
    m = new(n)
    m.cyl('y', (8, .6, 8), 2.7, 2.7, 8, 12, 'steel', cap0='dark', cap1='dark')
    m.ring('y', (8, 9, 8), 1.6, 3.2, 1.2, 12, 'red'); m.ring('y', (8, 2.4, 8), 1.6, 3.1, 1, 12, 'gold')
    m.cyl('y', (8, 8, 8), 1.4, 1.4, 5.4, 10, 'white', cap1='white')
    m.cyl('z', (8, 14, 6.4), 1.9, 1.9, 3.2, 10, 'steel', cap0='dark', cap1='dark'); m.cyl('z', (8, .8, 6.2), 1.7, 1.7, 3.6, 10, 'steel', cap0='dark', cap1='dark')
    m.cyl('y', (11.4, 2, 8), .7, .7, 6, 8, 'copper', cap1='copper')
    m.transform(0, rot('z', -38), (3.2, 5.4, 0))
    return m, 20, 12


def circuit(n):
    m = new(n)
    m.box(1, 15, 7, 8, 1, 15, 'green', bevel=.25, decals={'t': [('h', .2), ('h', .82), ('v', .17), ('v', .84), ('dots', .05, .05, .95, .95, 9, 9, 'gold')]})
    m.box(4.8, 11.2, 8, 9.6, 4.8, 11.2, 'black', bevel=.3); m.box(6.6, 9.4, 9.6, 10, 6.6, 9.4, 'glow', bevel=.1)
    for i in range(4):
        for a in range(4):
            s = m.mark(); m.box(-3 + i * 1.7, -2.2 + i * 1.7, 0, .7, 3.2, 5, 'gold'); m.transform(s, rot('y', a * 90), (8, 8, 8))
    m.box(2, 4, 8, 9.4, 2, 4.6, 'copper', bevel=.2); m.cyl('y', (13, 8, 3), 1, 1, 2.2, 8, 'blue', cap1='white'); m.cyl('y', (13, 8, 13), 1, 1, 1.8, 8, 'blue', cap1='white')
    return m, 45, 50


def quantum(n):
    m = new(n)
    m.box(1.4, 14.6, 5.4, 7, 1.4, 14.6, 'black', bevel=.4, decals={'t': [('dots', .04, .04, .96, .96, 11, 11, 'gold')]})
    m.box(3.2, 12.8, 7, 8.6, 3.2, 12.8, 'gt', bevel=.5)
    m.box(4.6, 11.4, 8.6, 9.2, 4.6, 11.4, 'black', bevel=.2)
    for i in range(3): m.ring('y', (8, 9.8 + i * .5, 8), 2.9 - i * .8, 3.3 - i * .8, .5, 16, 'violet' if i % 2 == 0 else 'glow')
    m.ell((8, 10.6, 8), (1.1, 1.1, 1.1), 'core', nlat=4, nlon=8)
    return m, 45, 46


def emitter(n):
    m = new(n)                                               # a housing with two slots
    m.box(1.6, 14.4, 2.8, 13.2, 3.6, 8, 'steel', bevel=1.1); m.box(3, 13, 4, 12, 8, 8.9, 'black', bevel=.4)
    for x in (4.1, 8.7): m.box(x, x + 3.2, 4.9, 11.1, 8.8, 9.5, 'glow', bevel=.2); m.box(x + .9, x + 2.3, 5.8, 10.2, 9.4, 9.8, 'core')
    for y in (1.8, 12.4): m.box(5.8, 10.2, y, y + 1.8, 4.6, 9.4, 'red', bevel=.4)
    return m, 28, 22


def thruster(n):
    m = new(n)
    m.cyl('y', (8, 8.6, 8), 3.4, 2.6, 5, 14, 'ti', cap1='dark'); m.cyl('y', (8, 2, 8), 5.4, 3.2, 6.6, 14, 'steel')
    m.ring('y', (8, 8.8, 8), 2, 4, 1.2, 14, 'red'); m.disc('y', (8, 2.4, 8), 5, 14, 'hot', sign=-1); m.ring('y', (8, 1.9, 8), 4, 5.6, .8, 14, 'dark', sign=-1)
    for i in range(6):
        s = m.mark(); m.box(-.5, .5, 2.4, 8.4, 3.8, 5.4, 'dark', bevel=.15); m.transform(s, rot('y', i * 60), (8, 0, 8))
    m.cyl('y', (12, 7, 8), .7, .7, 6, 8, 'copper', cap1='copper'); m.cyl('y', (4, 7, 8), .7, .7, 6, 8, 'copper', cap1='copper')
    return m, 20, -24


def visor(n):
    m = new(n)
    for sgn in (1, -1):
        s = m.mark()
        m.plate([(8, 5.4, 9), (15, 6.4, 6), (15, 10, 6), (8, 10.4, 9)], 1.2, 'dark', bevel=.3)
        m.plate([(8.8, 6.6, 9.3), (14, 7.3, 7), (14, 9.2, 7), (8.8, 9.3, 9.3)], .5, 'glow')
        if sgn < 0: m.transform(s, np.diag([-1., 1, 1]), (16, 0, 0)); [q.__setitem__('v', q['v'][::-1]) or q.__setitem__('n', q['n'][::-1]) or q.__setitem__('uv', q['uv'][::-1]) for q in m.quads[s:]]
    m.box(7.4, 8.6, 5.2, 10.8, 8.4, 9.6, 'gt', bevel=.2); m.box(14.6, 16, 5.6, 10.6, 3, 7, 'steel', bevel=.3); m.box(0, 1.4, 5.6, 10.6, 3, 7, 'steel', bevel=.3)
    return m, 16, 14


def cell(n):
    m = new(n)
    m.cyl('y', (8, 1.4, 8), 4, 4, 2.2, 14, 'steel', cap0='dark', cap1='steel'); m.cyl('y', (8, 3.6, 8), 3.2, 3.2, 8, 14, 'glow'); m.cyl('y', (8, 11.4, 8), 4, 4, 2, 14, 'steel', cap0='dark', cap1='steel')
    m.cyl('y', (8, 13.4, 8), 1.6, 1.4, 1.2, 10, 'copper', cap1='copper')
    for i in range(4):
        s = m.mark(); m.box(-.7, .7, 3.4, 11.8, 3, 3.9, 'dark', bevel=.15); m.transform(s, rot('y', i * 90 + 20), (8, 0, 8))
    m.ring('y', (8, 8, 8), 3.1, 3.7, .9, 14, 'dark')
    return m, 24, 18


def chip(n):
    m = new(n)
    m.box(3, 13, 7, 8.2, .8, 15.2, 'black', bevel=.35, decals={'t': [('rect', .12, .5, .88, .9, 'steel'), ('rect', .2, .58, .8, .82, 'glow'), ('h', .42)]})
    for i in range(5): m.box(3.8 + i * 1.8, 4.9 + i * 1.8, 8.2, 8.5, 11, 14.8, 'gold')
    return m, 40, 46


def uplink(n):
    m = new(n)                                               # handheld field terminal with a dish on top
    m.box(3.4, 12.6, 1, 9.6, 5.6, 10, 'steel', bevel=.7, decals={'k': [('h', .5)]}); m.box(4.2, 11.8, 3.6, 8.8, 9.9, 10.5, 'black', bevel=.2); m.plate([(4.8, 4.2, 10.8), (11.2, 4.2, 10.8), (11.2, 8.2, 10.8), (4.8, 8.2, 10.8)], .3, 'glow')
    m.ring('z', (8, 6.2, 11), .9, 1.5, .3, 12, 'core'); m.box(4.8, 6.6, 1.7, 3, 9.9, 10.7, 'red', bevel=.2); m.box(7.1, 8.9, 1.7, 3, 9.9, 10.7, 'gold', bevel=.2); m.box(9.4, 11.2, 1.7, 3, 9.9, 10.7, 'red', bevel=.2)
    m.box(2.4, 3.6, .6, 10, 6.4, 9.4, 'red', bevel=.3); m.box(12.4, 13.6, .6, 10, 6.4, 9.4, 'red', bevel=.3); m.cyl('y', (8, 9.6, 7.8), .6, .5, 2.6, 8, 'dark')
    s = m.mark(); m.cyl('y', (0, 0, 0), .8, 4.2, 1.6, 16, 'white', cap1='white'); m.ring('y', (0, 1.7, 0), 3.4, 4.3, .4, 16, 'gt'); m.cyl('y', (0, 1, 0), .3, .2, 2.4, 6, 'steel', cap1='hot'); m.transform(s, rot('x', 38) @ rot('z', -14), (8, 12, 7.8))
    return m, 26, 20


def earpiece(n):
    m = new(n)                                               # in-ear unit: speaker, hook over the ear, boom with the microphone
    m.cyl('z', (8.6, 8.6, 5.6), 4.4, 4.0, 2.6, 24, 'black', cap1='dark'); m.ring('z', (8.6, 8.6, 8.8), 2.5, 3.5, .7, 24, 'steel', chamfer=.2); m.ring('z', (8.6, 8.6, 8.7), 1.5, 2.3, .4, 20, 'glow'); m.disc('z', (8.6, 8.6, 8.5), 1.4, 16, 'core')
    for i in range(9):
        a, b = math.radians(28 + i * 19), math.radians(28 + (i + 1) * 19); c = lambda t, r: (8.6 + math.cos(t) * r, 8.6 + math.sin(t) * r)
        m.plate([(*c(a, 4.6), 7.4), (*c(a, 5.8), 7.4), (*c(b, 5.8), 7.4), (*c(b, 4.6), 7.4)], 1.1, 'dark' if i < 7 else 'red')
    s = m.mark(); m.box(0, 6.6, -.7, .7, 0, 1.4, 'steel', bevel=.35); m.box(5.8, 8.2, -1.05, 1.05, -.2, 1.6, 'black', bevel=.45); m.box(6.4, 7.6, -.4, .4, 1.55, 1.8, 'glow'); m.transform(s, rot('z', 222), (6.2, 6.4, 6.6))
    return m, 24, 14


def reactor(n, tier):
    """what a suit runs on: a lantern of scrap, a bundle of rods, a cage with a crystal, a captive star"""
    m = new(n)
    if tier in (0, 2):
        body, inside, tip = ('copper', 'hot', 'amber') if tier == 0 else ('ti', 'glow', 'core')
        m.box(2.6, 13.4, .8, 3.2, 2.6, 13.4, body, bevel=.6); m.box(3.4, 12.6, 3.2, 4, 3.4, 12.6, 'dark'); m.box(2.6, 13.4, 13, 15.2, 2.6, 13.4, body, bevel=.6); m.box(5.4, 10.6, 15.2, 16.4, 5.4, 10.6, 'dark', bevel=.3)
        for x in (3, 11.6):
            for z in (3, 11.6): m.box(x, x + 1.4, 3, 13.2, z, z + 1.4, 'dark' if tier == 0 else 'red', bevel=.2)
        m.ell((8, 8.2, 8), (3.7, 4.6, 3.7), inside, nlat=2, nlon=4, smooth=False); m.ell((8, 8.2, 8), (1.5, 5.0, 4.0), tip, nlat=2, nlon=4, smooth=False)
        return m, 26, 14
    if tier == 1:
        m.cyl('y', (8, 1, 8), 5.6, 5.6, 2.4, 8, 'steel', cap0='dark', cap1='dark'); m.cyl('y', (8, 12.4, 8), 5.6, 5.0, 2.2, 8, 'steel', cap0='dark', cap1='steel')
        for i in range(5): a = i * math.tau / 5; m.cyl('y', (8 + math.cos(a) * 3.3, 3.4, 8 + math.sin(a) * 3.3), 1.15, 1.15, 9, 8, 'pd' if i % 2 else 'ivory')
        m.cyl('y', (8, 3.4, 8), 1.3, 1.3, 9, 8, 'violet'); return m, 24, 16
    m.ell((8, 8, 8), (4.0, 4.0, 4.0), 'violet', nlat=8, nlon=14); m.ell((8, 8, 8.9), (2.6, 2.6, 3.3), 'ivory', nlat=6, nlon=10)
    for a in (38, -38): s = m.mark(); m.ring('y', (0, -.5, 0), 6.0, 7.3, 1.1, 24, 'gt', chamfer=.2); m.transform(s, rot('z', a) @ rot('x', 16), (8, 8, 8))
    return m, 22, 14


def upgrade(n, mark, mat):
    m = new(n)
    m.box(1.6, 14.4, 1.6, 14.4, 5, 7.4, 'dark', bevel=.8, decals={'f': [('rivets', 6, 2, 2)]}); m.box(2.8, 13.2, 2.8, 13.2, 7.4, 8, mat, bevel=.3)
    s = m.mark()
    if mark == 'reactor': m.plate([(8, 3.6, 8.9), (11.6, 8, 8.9), (8, 12.4, 8.9), (4.4, 8, 8.9)], .5, 'glow'); m.plate([(8, 5.8, 9.4), (9.8, 8, 9.4), (8, 10.2, 9.4), (6.2, 8, 9.4)], .4, 'core')
    if mark == 'thruster': m.plate([(5, 4.6, 8.9), (11, 4.6, 8.9), (9.4, 8.4, 8.9), (6.6, 8.4, 8.9)], .6, 'hot'); m.plate([(6.4, 8.8, 8.9), (9.6, 8.8, 8.9), (9.6, 11.6, 8.9), (6.4, 11.6, 8.9)], .6, 'white')
    if mark == 'pulsar': m.box(4.8, 7.2, 4.4, 11.6, 8, 9.2, 'white', bevel=.2); m.box(8.8, 11.2, 4.4, 11.6, 8, 9.2, 'white', bevel=.2)
    if mark == 'plating': m.plate([(8, 3.8, 9), (11.6, 6.6, 9), (11.6, 11.6, 9), (8, 12.2, 9)], .7, 'ti'); m.plate([(4.4, 6.6, 9), (8, 3.8, 9), (8, 12.2, 9), (4.4, 11.6, 9)], .7, 'steel')
    for i in range(3): m.box(4.6 + i * 2.5, 6.3 + i * 2.5, .4, 1.8, 5.4, 7, 'gold')
    return m, 24, 18


def helium(n):
    m = new(n)
    for x, z, h, r, tilt in ((8, 8, 12, 2.3, 4), (4.8, 8.6, 7.4, 1.6, 20), (11.4, 8.8, 8.2, 1.7, -18), (7, 11, 5, 1.3, 12), (10, 6, 6, 1.4, -8)):
        s = m.mark(); m.cyl('y', (0, 0, 0), r, r, h * .72, 6, 'glow'); m.cyl('y', (0, h * .72, 0), r, .1, h * .28, 6, 'core', cap1='core'); m.transform(s, rot('z', tilt), (x, 2.6, z))
    m.cyl('y', (8, 1, 8.4), 6, 4.6, 2.2, 9, 'steel', cap0='dark', cap1='dark')
    return m, 24, 14


def fusion(n):
    m = new(n)                                               # ring of plasma held between two shells
    m.cyl('z', (8, 8, 4.4), 6, 7.2, 2.4, 24, 'dark', cap0='dark'); m.ring('z', (8, 8, 8), 5.8, 7.2, 1.6, 24, 'gt', chamfer=.5); m.disc('z', (8, 8, 7), 5.8, 24, 'black'); m.ring('z', (8, 8, 8.1), 2.9, 4.9, 1.1, 24, 'core'); m.ring('z', (8, 8, 8.3), 3.5, 4.3, 1.2, 24, 'white')
    for i in range(6): s = m.mark(); m.box(-.7, .7, 2.3, 5.9, .4, 1.9, 'steel', bevel=.25); m.transform(s, rot('z', i * 60 + 30), (8, 8, 7))
    m.cyl('z', (8, 8, 7), 2.2, 1.8, 2, 12, 'red', cap1='gold')
    return m, 22, 18


def scrap(n):
    m = new(n); r = np.random.default_rng(12)                 # bent plates, a pipe, a bolt
    for i, (x, y, z, w, d, k) in enumerate(((8, 2.6, 8, 12, 10, 'rock2'), (5.4, 4.4, 9.4, 8, 6, 'iron'), (10.8, 4.8, 7.4, 7, 7, 'steel'), (7.6, 6.6, 6.8, 8, 5, 'rust'), (9.4, 8.0, 9.6, 6, 5, 'iron'))):
        s = m.mark(); m.box(-w / 2, 0, -.5, .5, -d / 2, d / 2, k, bevel=.2, decals={'t': [('rivets', 3, 2, 3)]}); m.transform(s, rot('y', r.uniform(-60, 60)) @ rot('z', r.uniform(-22, 10)) @ rot('x', r.uniform(-18, 18)), (x, y, z)); s = m.mark()
        m.box(0, w / 2, -.5, .5, -d / 2, d / 2, k, bevel=.2); m.transform(s, rot('y', r.uniform(-60, 60)) @ rot('z', r.uniform(4, 34)), (x, y + .2, z))
    s = m.mark(); m.cyl('x', (-4.5, 0, 0), .9, .9, 9, 8, 'copper', cap0='dark', cap1='dark'); m.transform(s, rot('y', 38) @ rot('z', 24), (8.4, 9.2, 8)); return m, 32, 34


def book(n):
    m = new(n)
    m.box(1.6, 14.0, 4.0, 5.2, 2.2, 13.8, 'blue', bevel=.35)                      # back cover
    m.box(2.6, 13.4, 5.2, 8.6, 2.8, 13.2, 'white', bevel=.2)                      # pages
    for i in range(3): m.box(13.38, 13.5, 5.9 + i * .9, 6.2 + i * .9, 3.0, 13.0, 'iron')
    m.box(1.6, 14.0, 8.6, 9.8, 2.2, 13.8, 'blue', bevel=.35)                      # front cover
    m.cyl('z', (2.3, 6.9, 2.2), 2.9, 2.9, 11.6, 12, 'blue', cap0='dark', cap1='dark')   # spine
    for a, b in ((2.2, 4.4), (11.6, 13.8)):
        m.box(11.8, 14.2, 9.5, 10.2, a, b, 'gt', bevel=.2)
    m.ring('y', (8.4, 9.7, 8), 2.5, 3.6, .8, 18, 'gt')
    m.cyl('y', (8.4, 9.7, 8), 2.1, 1.8, .8, 14, 'glow', cap1='core')
    for i in range(3):
        s = m.mark(); m.box(2.2, 4.4, 9.7, 10.3, -.35, .35, 'gt'); m.transform(s, rot('y', 90 + i * 120), (8.4, 0, 8))
    m.box(13.2, 14.9, 5.6, 9.2, 7, 9, 'gt', bevel=.25)                            # clasp
    return m, 32, 52


ICONS = dict(
    quest_book=book,
    scrap_metal=scrap,
    helium_3=helium, fusion_core=fusion,
    raw_titanium=lambda n: raw(n, 'ti'), titanium_ingot=lambda n: ingot(n, 'ti'), raw_palladium=lambda n: raw(n, 'pd'), palladium_ingot=lambda n: ingot(n, 'pd'), gold_titanium_ingot=lambda n: ingot(n, 'gt'),
    iron_plate=lambda n: plate(n, 'iron'), titanium_plate=lambda n: plate(n, 'ti'), gold_titanium_plate=lambda n: plate(n, 'gt'), nanites=nanites, servo_motor=servo, heavy_servo=lambda n: servo(n, True), hydraulic_piston=piston,
    precision_circuit=circuit, quantum_processor=quantum, pulsar_emitter=emitter, flight_thruster=thruster, hud_visor=visor, power_cell=cell, data_chip=chip, orbital_uplink=uplink, jim_earpiece=earpiece,
    mini_flux_core=lambda n: reactor(n, 0), palladium_core=lambda n: reactor(n, 1), flux_core=lambda n: reactor(n, 2), exotic_core=lambda n: reactor(n, 3),
    reactor_upgrade=lambda n: upgrade(n, 'reactor', 'blue'), thruster_upgrade=lambda n: upgrade(n, 'thruster', 'steel'), pulsar_upgrade=lambda n: upgrade(n, 'pulsar', 'red'), plating_upgrade=lambda n: upgrade(n, 'plating', 'gt'))


def icon(name, size=32):
    m, yaw, pitch = ICONS[name](name)
    V = np.concatenate([q['v'] for q in m.quads]); R = rot('x', pitch) @ rot('y', yaw); c = (V.min(0) + V.max(0)) / 2; p = (V - c) @ R.T
    c = c + np.linalg.inv(R) @ ((p.min(0) + p.max(0)) / 2 * [1, 1, 0]); ext = max(np.ptp(p[:, 0]), np.ptp(p[:, 1])); S = 224; sc = S * .93 / ext
    a, b = [np.array(render(m, size=(S, S), yaw=yaw, pitch=pitch, center=c, scale=sc, bg=(k,) * 3, glowpow=.12), float) for k in (0, 90)]
    al = np.clip(1 - (b - a).mean(-1) / 90, 0, 1); rgb = np.where(al[..., None] > .5, a, 0)
    # premultiplied box filter down to sprite size, crisp alpha, dark contour
    k = S // size; pm = (rgb * al[..., None]).reshape(size, k, size, k, 3).mean((1, 3)); A = al.reshape(size, k, size, k).mean((1, 3))
    rgb = pm / np.maximum(A, 1e-3)[..., None]; solid = A > .42
    nb = np.zeros_like(solid); nb[1:] |= ~solid[:-1]; nb[:-1] |= ~solid[1:]; nb[:, 1:] |= ~solid[:, :-1]; nb[:, :-1] |= ~solid[:, 1:]; nb[0] = nb[-1] = True; nb[:, 0] = nb[:, -1] = True
    lum = rgb.mean(-1); rgb = np.where((nb & solid)[..., None], rgb * np.where(lum > 215, .85, .5)[..., None], rgb * 1.06)
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 255), solid * 255.]).astype(np.uint8), 'RGBA')
