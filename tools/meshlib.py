"""Orbitwright mesh toolkit: builds plates, paints a texture atlas and writes .smesh files.

Authoring space: x = viewer's right, y = up, z = towards the viewer (front). Units are 1/16 block.
'suit' meshes are converted to Minecraft's biped model space (y down, front = -z) on export.
"""
import json, math, struct, zlib
import numpy as np
from PIL import Image

FACES = {  # corner index = x + 2*y + 4*z ; counter-clockwise seen from outside
    'r': (1, 3, 7, 5), 'l': (4, 6, 2, 0), 't': (2, 6, 7, 3), 'b': (0, 1, 5, 4), 'f': (4, 5, 7, 6), 'k': (1, 0, 2, 3)}
F_EMISSIVE = 1
F_GLASS = 2
F_BASE = 4       # fitted under-layer: spreads over the limb before any plate arrives


class Mat:
    def __init__(self, color, noise=.035, brush=.05, hi=.22, lo=.30, gloss=.5, wear=0., wearc=(190, 190, 195),
                 rust=0., glow=False, glass=False, grad=.10):
        self.color = np.array(color, float)
        self.noise, self.brush, self.hi, self.lo, self.gloss = noise, brush, hi, lo, gloss
        self.wear, self.wearc, self.rust = wear, np.array(wearc, float), rust
        self.glow, self.glass, self.grad = glow, glass, grad


def slopes(H, left, top, cell, UX, VX):
    """How steep a relief is at any place, smoothed over its steps."""
    P = np.pad(H, 2, 'edge'); k = np.array([1, 2, 1]) / 4.
    for ax in (0, 1): P = np.apply_along_axis(lambda r: np.convolve(np.pad(r, 1, 'edge'), k, 'valid'), ax, P)
    gy, gx = np.gradient(P, cell)
    def at(g): return lambda r, c: float(_bilinear(g, r + 1.5, c + 1.5))
    return dict(left=left, top=top, cell=cell, UX=UX, VX=VX, gx=at(gx), gy=at(gy))


def _bilinear(g, r, c):
    r, c = np.clip(r, 0, g.shape[0] - 1.001), np.clip(c, 0, g.shape[1] - 1.001); i, j = int(r), int(c); y, x = r - i, c - j
    return (g[i, j] * (1 - x) + g[i, j + 1] * x) * (1 - y) + (g[i + 1, j] * (1 - x) + g[i + 1, j + 1] * x) * y


class Mesh:
    def __init__(self, name, mats, density=3, space='suit', seed=1):
        self.name, self.mats, self.density, self.space = name, mats, density, space
        self.rng = np.random.default_rng(zlib.crc32(name.replace('mk_', 'mark_').encode()) + seed)
        self.bones, self.order = {}, []
        self.quads = []          # dict(bone, group, v[4][3], n[4][3], patch, uv[4][2], gloss, flags)
        self.groups = []         # (bone, order)
        self.patches, self.small = [], {}
        self._bone, self._group, self.mirroring = None, None, False
        self.least = .01         # steps of a relief lower than this get no wall
        self.fields = []         # heights of the reliefs
        self.nano = False        # nanotech: every cell knows its distance from the reactor instead

    # ---- structure
    def bone(self, name, pivot=(0, 0, 0), parent=None):
        if name not in self.bones:
            self.bones[name] = (tuple(map(float, pivot)), parent); self.order.append(name)
        self._bone = name; self._group = None
        return self

    def at(self, bone):
        self._bone = bone; self._group = None
        return self

    def group(self, order=None):
        self.groups.append([self._bone, order]); self._group = len(self.groups) - 1
        return self._group

    # ---- painting
    def _patch(self, mat, poly, edges, decals, dens):
        """poly: Nx2 in units (origin at 0,0). Returns (patch id, uv in texels)."""
        w = max(1, int(math.ceil(poly[:, 0].max() * dens))); h = max(1, int(math.ceil(poly[:, 1].max() * dens)))
        m = self.mats[mat]
        area = w * h
        if m.glow and not decals:
            key = (mat, 'glow')
            if key not in self.small:
                self.patches.append(np.dstack([np.full((3, 3), c) for c in (*m.color, 255.)])); self.small[key] = len(self.patches) - 1
            return self.small[key], np.full((len(poly), 2), 1.5)
        if (min(w, h) <= 2 or area <= 14) and not decals:
            key = (mat, 'sm', int(self.rng.integers(6)))
            if key not in self.small:
                a = self._base(m, 5, 5); a[..., :3] *= 1 + m.hi * .35
                self.patches.append(np.clip(a, 0, 255)); self.small[key] = len(self.patches) - 1
            s = np.minimum(poly * dens, 4) + .5
            return self.small[key], s
        a = self._base(m, h, w)
        yy, xx = np.mgrid[0:h, 0:w] + .5
        if edges:
            P = poly * dens
            for i in range(len(P)):
                p, q = P[i], P[(i + 1) % len(P)]
                d = q - p; L = math.hypot(*d)
                if L < .5: continue
                dist = np.abs((xx - p[0]) * d[1] - (yy - p[1]) * d[0]) / L
                nx, ny = d[1] / L, -d[0] / L
                c = P.mean(0) - (p + q) / 2
                if nx * c[0] + ny * c[1] > 0: nx, ny = -nx, -ny      # outward (y down in texture)
                up = -ny * .8 - nx * .35
                band = dist < 1.0
                a[band, :3] *= (1 + m.hi * up) if up > 0 else (1 + m.lo * up)
                if m.wear > 0:
                    r = self.rng.random((h, w))
                    k = (dist < 1.6) & (r < m.wear)
                    a[k, :3] = a[k, :3] * .35 + m.wearc * .65
        if m.wear > 0:
            for _ in range(int(area * m.wear / 90) + (self.rng.random() < m.wear)):
                x, y = self.rng.integers(0, w), self.rng.integers(0, h); dx = self.rng.choice([-1, 1])
                for t in range(self.rng.integers(2, 6)):
                    X, Y = x + t * dx, y + t // 2
                    if 0 <= X < w and 0 <= Y < h: a[Y, X, :3] = a[Y, X, :3] * .5 + m.wearc * .5
        for dc in decals or ():
            self._decal(a, m, dc, w, h)
        self.patches.append(np.clip(a, 0, 255))
        return len(self.patches) - 1, np.clip(poly * dens, .02, None) * [1, 1]

    def _base(self, m, h, w):
        r = self.rng
        a = np.ones((h, w, 4)) * 255
        k = 1 + r.normal(0, m.noise, (h, w)) + np.repeat(r.normal(0, m.brush, (h, 1)), w, 1) * .7
        k += np.linspace(m.grad, -m.grad, h)[:, None] if h > 3 else 0
        a[..., :3] = m.color * k[..., None]
        if m.rust > 0:
            blob = r.random((h, w))
            for _ in range(2):
                blob = (blob + np.roll(blob, 1, 0) + np.roll(blob, 1, 1) + np.roll(blob, -1, 1)) / 4
            t = np.clip((blob - .5) * 6 + m.rust - .5, 0, 1)[..., None]
            a[..., :3] = a[..., :3] * (1 - t) + np.array([104, 66, 42]) * (1 + r.normal(0, .08, (h, w)))[..., None] * t
        if m.glass: a[..., 3] = 120 if m.glass is True else m.glass
        return a

    def _decal(self, a, m, dc, w, h):
        k = dc[0]
        c = lambda col: (self.mats[col].color if isinstance(col, str) else np.array(col, float))
        X = lambda f: int(np.clip(round(f * w), 0, w)); Y = lambda f: int(np.clip(round((1 - f) * h), 0, h))
        if k == 'h':            # panel line at height f
            y = min(h - 1, Y(dc[1])); a[y, :, :3] *= .45
            if y + 1 < h: a[y + 1, :, :3] *= 1.16
        elif k == 'v':
            x = min(w - 1, X(dc[1])); a[:, x, :3] *= .45
            if x + 1 < w: a[:, x + 1, :3] *= 1.16
        elif k == 'rect':       # x0,y0,x1,y1,color
            _, x0, y0, x1, y1, col = dc; a[Y(y1):max(Y(y1) + 1, Y(y0)), X(x0):max(X(x0) + 1, X(x1)), :3] = c(col)
        elif k == 'vent':       # x0,y0,x1,y1,n
            _, x0, y0, x1, y1, n = dc; A, B = Y(y1), Y(y0)
            for i in range(n):
                y = A + int((i + .5) * (B - A) / n)
                if y < h: a[y, X(x0):X(x1), :3] *= .30
                if y + 1 < min(h, B): a[y + 1, X(x0):X(x1), :3] *= 1.2
        elif k == 'rivets':     # inset, nx, ny
            _, ins, nx, ny = dc
            for i in range(nx):
                for j in range(ny):
                    if 0 < i < nx - 1 and 0 < j < ny - 1: continue
                    x = int(ins + i * (w - 1 - 2 * ins) / max(1, nx - 1)); y = int(ins + j * (h - 1 - 2 * ins) / max(1, ny - 1))
                    if 0 <= x < w and 0 <= y < h:
                        a[y, x, :3] = np.clip(a[y, x, :3] * 1.22 + 8, 0, 255)
                        if y + 1 < h: a[y + 1, x, :3] *= .62
        elif k == 'hazard':     # x0,y0,x1,y1
            _, x0, y0, x1, y1 = dc
            for y in range(Y(y1), Y(y0)):
                for x in range(X(x0), X(x1)):
                    a[y, x, :3] = (214, 168, 34) if ((x + y) // 3) % 2 else (30, 30, 32)
        elif k == 'dots':       # x0,y0,x1,y1,nx,ny,color
            _, x0, y0, x1, y1, nx, ny, col = dc
            for i in range(nx):
                for j in range(ny):
                    x = int((x0 + (i + .5) * (x1 - x0) / nx) * w); y = int((1 - (y0 + (j + .5) * (y1 - y0) / ny)) * h)
                    if 0 <= x < w and 0 <= y < h: a[y, x, :3] = c(col)

    # ---- polygons
    def poly(self, pts, mat, normals=None, edges=True, decals=None, dens=None):
        """convex 3- or 4-gon, counter-clockwise from outside"""
        P = np.array(pts, float)
        n = np.cross(P[1] - P[0], P[2] - P[0])
        if len(P) == 4: n = np.cross(P[2] - P[0], P[3] - P[1])
        L = np.linalg.norm(n)
        if L < 1e-7: return
        n /= L
        up = np.array([0, 1., 0]) if abs(n[1]) < .85 else np.array([0, 0, -1. if n[1] > 0 else 1.])
        u = np.cross(up, n); u /= np.linalg.norm(u); v = np.cross(n, u)
        c2 = np.stack([P @ u, -(P @ v)], 1); c2 -= c2.min(0)
        m = self.mats[mat]
        pid, uv = self._patch(mat, c2, edges, decals, dens or self.density)
        N = np.array(normals, float) if normals is not None else np.repeat(n[None], len(P), 0)
        if len(P) == 3:
            P = np.vstack([P, P[2]]); uv = np.vstack([uv, uv[2]]); N = np.vstack([N, N[2]])
        if self._group is None: self.group()
        fl = (F_EMISSIVE if m.glow else 0) | (F_GLASS if m.glass else 0)
        self.quads.append(dict(bone=self._bone, group=self._group, v=P, n=N, patch=pid, uv=uv, gloss=m.gloss, flags=fl))

    # ---- primitives
    def hexa(self, c, mat, bevel=0., skip='', mats=None, decals=None, bmat=None, dens=None, order=None):
        """c: 8 corners indexed x+2y+4z. Bevelled plate."""
        self.group(order)
        c = np.array(c, float); mats = mats or {}; decals = decals or {}
        inset = {}
        for f, idx in FACES.items():
            for i, ci in enumerate(idx):
                p = c[ci]; a = c[idx[i - 1]] - p; b = c[idx[(i + 1) % 4]] - p
                la, lb = np.linalg.norm(a), np.linalg.norm(b)
                q = p.copy()
                if bevel > 0:
                    if la > 1e-6: q = q + a / la * min(bevel, la * .45)
                    if lb > 1e-6: q = q + b / lb * min(bevel, lb * .45)
                inset[f, ci] = q
        for f, idx in FACES.items():
            if f in skip: continue
            self.poly([inset[f, i] for i in idx], mats.get(f, mat), decals=decals.get(f), dens=dens)
        if bevel > 0:
            bm = bmat or mat; done = set()
            for f, idx in FACES.items():
                for i in range(4):
                    p, q = idx[i], idx[(i + 1) % 4]
                    e = frozenset((p, q))
                    if e in done: continue
                    done.add(e)
                    g = next(k for k, ix in FACES.items() if k != f and p in ix and q in ix)
                    if f in skip and g in skip: continue
                    self.poly([inset[f, q], inset[f, p], inset[g, p], inset[g, q]], mats.get(f, bm), edges=False)
            for ci in range(8):
                fs = [f for f, ix in FACES.items() if ci in ix]
                if all(f in skip for f in fs): continue
                t = [inset[f, ci] for f in fs]
                n = np.cross(t[1] - t[0], t[2] - t[0])
                if np.dot(n, c[ci] - c.mean(0)) < 0: t = [t[0], t[2], t[1]]
                self.poly(t, bm, edges=False)

    def box(self, x0, x1, y0, y1, z0, z1, mat, **k):
        self.hexa([(x1 if i & 1 else x0, y1 if i & 2 else y0, z1 if i & 4 else z0) for i in range(8)], mat, **k)

    def taper(self, y0, y1, b, t, mat, **k):
        """vertical frustum: b/t = (x0,x1,z0,z1) at bottom / top"""
        r = [(b, y0), (t, y1)]
        self.hexa([(r[i >> 1 & 1][0][i & 1], r[i >> 1 & 1][1], r[i >> 1 & 1][0][2 + (i >> 2)]) for i in range(8)], mat, **k)

    def plate(self, front, thick, mat, **k):
        """front: 4 points (bl, br, tr, tl) seen from outside; extruded inwards by thick (vector or scalar)"""
        F = np.array(front, float)
        n = np.cross(F[2] - F[0], F[3] - F[1]); n /= np.linalg.norm(n)
        d = -n * thick if np.isscalar(thick) else np.array(thick, float)
        B = F + d
        self.hexa([B[0], B[1], B[3], B[2], F[0], F[1], F[3], F[2]], mat, **k)

    def cyl(self, axis, c, r0, r1, length, seg, mat, cap0=None, cap1=None, smooth=True, phase=.5, rx=1., ry=1., order=None, keep=False):
        """frustum from c along +axis; r0 at c, r1 at c+length"""
        if not keep: self.group(order)
        c = np.array(c, float); ax = 'xyz'.index(axis)
        A = np.eye(3)[ax]; U = np.eye(3)[(ax + 1) % 3]; V = np.eye(3)[(ax + 2) % 3]
        ang = [(i + phase) * 2 * math.pi / seg for i in range(seg)]
        d = [U * math.cos(a) * rx + V * math.sin(a) * ry for a in ang]
        s = (r0 - r1) / length if length else 0
        for i in range(seg):
            j = (i + 1) % seg
            p = [c + d[i] * r0, c + d[j] * r0, c + A * length + d[j] * r1, c + A * length + d[i] * r1]
            ns = None
            if smooth:
                n0, n1 = d[i] + A * s, d[j] + A * s
                n0, n1 = n0 / np.linalg.norm(n0), n1 / np.linalg.norm(n1); ns = [n0, n1, n1, n0]
            if r1 < 1e-6: self.poly(p[:3], mat, normals=ns[:3] if ns else None, edges=False)
            elif r0 < 1e-6: self.poly([p[0], p[2], p[3]], mat, normals=[ns[0], ns[2], ns[3]] if ns else None, edges=False)
            else: self.poly(p, mat, normals=ns, edges=False)
        for cap, r, off, flip in ((cap0, r0, 0, True), (cap1, r1, length, False)):
            if cap and r > 1e-6: self._disc(c + A * off, d, r, cap, flip)

    def _disc(self, c, d, r, mat, flip):
        n = len(d); pts = [c + x * r for x in d]
        if flip: pts = pts[::-1]
        i = 1
        while i < n - 1:
            if i + 2 < n + 0: self.poly([pts[0], pts[i], pts[i + 1], pts[i + 2]], mat, edges=False); i += 2
            else: self.poly([pts[0], pts[i], pts[i + 1]], mat, edges=False); i += 1

    def disc(self, axis, c, r, seg, mat, sign=1, phase=.5, rx=1., ry=1., order=None, keep=False):
        if not keep: self.group(order)
        ax = 'xyz'.index(axis); U = np.eye(3)[(ax + 1) % 3]; V = np.eye(3)[(ax + 2) % 3]
        d = [U * math.cos(a) * rx + V * math.sin(a) * ry for a in [(i + phase) * 2 * math.pi / seg for i in range(seg)]]
        self._disc(np.array(c, float), d, r, mat, sign < 0)

    def ring(self, axis, c, rin, rout, depth, seg, mat, sign=1, phase=.5, inner=None, order=None, a0=0, a1=None, chamfer=0., keep=False):
        """annulus whose face looks along sign*axis, with walls going back by depth"""
        if not keep: self.group(order)
        ax = 'xyz'.index(axis); A = np.eye(3)[ax] * sign; U = np.eye(3)[(ax + 1) % 3]; V = np.eye(3)[(ax + 2) % 3] * sign
        c = np.array(c, float); a1 = seg if a1 is None else a1
        D = lambda i: U * math.cos((i + phase) * 2 * math.pi / seg) + V * math.sin((i + phase) * 2 * math.pi / seg)
        for i in range(a0, a1):
            p, q = D(i), D(i + 1); o = rout - chamfer
            self.poly([c + p * rin, c + p * o, c + q * o, c + q * rin], mat, edges=False)
            if chamfer: self.poly([c + p * o, c + p * rout - A * chamfer, c + q * rout - A * chamfer, c + q * o], mat, edges=False)
            b = c - A * depth; t = c - A * chamfer
            self.poly([t + p * rout, b + p * rout, b + q * rout, t + q * rout], mat, normals=[p, p, q, q], edges=False)
            self.poly([c + q * rin, b + q * rin, b + p * rin, c + p * rin], inner or mat, normals=[-q, -q, -p, -p], edges=False)
        for i, s in ((a0, 1), (a1, -1)):
            if a1 - a0 < seg:
                p = D(i); b = c - A * depth
                pts = [c + p * rin, b + p * rin, b + p * rout, c + p * rout]
                self.poly(pts if s > 0 else pts[::-1], mat, edges=False)

    def ell(self, c, r, mat, lat=(-90, 90), lon=(0, 360), nlat=5, nlon=10, e=1., order=None, smooth=True, matfn=None, thick=0):
        """(super-)ellipsoid patch; lon 0 = +z (front), 90 = +x. e<1 gives rounded boxes."""
        self.group(order)
        c, r = np.array(c, float), np.array(r, float)
        sp = lambda v: math.copysign(abs(v) ** e, v)
        def pt(la, lo):
            la, lo = math.radians(la), math.radians(lo)
            return c + r * [sp(math.cos(la)) * sp(math.sin(lo)), sp(math.sin(la)), sp(math.cos(la)) * sp(math.cos(lo))]
        def nr(la, lo):
            la, lo = math.radians(la), math.radians(lo); k = 2 - e
            f = lambda v: math.copysign(abs(v) ** k, v)
            n = np.array([f(math.cos(la)) * f(math.sin(lo)), f(math.sin(la)), f(math.cos(la)) * f(math.cos(lo))]) / r
            return n / (np.linalg.norm(n) + 1e-9)
        las = np.linspace(*lat, nlat + 1); los = np.linspace(*lon, nlon + 1)
        for i in range(nlat):
            for j in range(nlon):
                k = [(las[i], los[j]), (las[i], los[j + 1]), (las[i + 1], los[j + 1]), (las[i + 1], los[j])]
                p = [pt(*q) for q in k]; ns = [nr(*q) for q in k] if smooth else None
                mm = matfn((las[i] + las[i + 1]) / 2, (los[j] + los[j + 1]) / 2) if matfn else mat
                if mm is None: continue
                if np.linalg.norm(p[2] - p[3]) < 1e-4: self.poly(p[:3], mm, normals=ns and ns[:3], edges=False)
                elif np.linalg.norm(p[0] - p[1]) < 1e-4: self.poly([p[0], p[2], p[3]], mm, normals=ns and [ns[0], ns[2], ns[3]], edges=False)
                else: self.poly(p, mm, normals=ns, edges=False)

    def prism(self, pts, axis, a0, a1, mat, side=None, caps='01', order=None, decals=None):
        """extrude a convex polygon (ccw seen from +axis) along axis between a0 and a1"""
        self.group(order)
        ax = 'xyz'.index(axis); U, V = np.eye(3)[(ax + 1) % 3], np.eye(3)[(ax + 2) % 3]; A = np.eye(3)[ax]
        if axis == 'z': U, V = np.eye(3)[0], np.eye(3)[1]
        if axis == 'y': U, V = np.eye(3)[2], np.eye(3)[0]
        if axis == 'x': U, V = np.eye(3)[1], np.eye(3)[2]
        lo = [U * p[0] + V * p[1] + A * a0 for p in pts]; hi = [U * p[0] + V * p[1] + A * a1 for p in pts]; n = len(pts)
        for cap, ps in (('1', hi), ('0', lo[::-1])):
            if cap in caps:
                if n <= 4: self.poly(ps, mat, decals=decals)
                else:
                    i = 1
                    while i < n - 1:
                        if i + 2 < n: self.poly([ps[0], ps[i], ps[i + 1], ps[i + 2]], mat, edges=False); i += 2
                        else: self.poly([ps[0], ps[i], ps[i + 1]], mat, edges=False); i += 1
        for i in range(n):
            j = (i + 1) % n; self.poly([lo[i], lo[j], hi[j], hi[i]], side or mat, edges=False)

    # ---- blocky armour: a pixel map whose cells rise to different heights
    def relief(self, face, left, top, rows, key, base, cell=.5, mirror=True, floor=.3, along=None, dy=0.):
        """rows of characters seen from outside; key: char -> (material, height above base). '.' is a hole.
        base: coordinate of the skin surface; heights are added outwards."""
        rows = [r + r[::-1] for r in rows] if mirror else rows
        R, C = len(rows), max(map(len, rows)); rows = [r.ljust(C, '.') for r in rows]; s = max(1, round(cell * self.density))
        at = {'f': lambda u, v, h: (u, v, base + h), 'k': lambda u, v, h: (-u, v, base - h), 'r': lambda u, v, h: (base + h, v, -u),
              'l': lambda u, v, h: (base - h, v, u), 't': lambda u, v, h: (u, base + h, -v), 'b': lambda u, v, h: (u, base - h, v)}[face]
        get = lambda r, c: key.get(rows[r][c]) if 0 <= r < R and 0 <= c < C else None
        H = lambda r, c: (get(r, c) or (0, floor))[1]
        arts = {}; img = np.zeros((R * s, C * s, 4)); img[..., 3] = 255
        for r in range(R):
            for c in range(C):
                k = get(r, c)
                if not k: continue
                m = self.mats[k[0]]
                if k[0] not in arts: arts[k[0]] = self._base(m, R * s, C * s)
                t = arts[k[0]][r * s:(r + 1) * s, c * s:(c + 1) * s].copy(); h = k[1]
                if not m.glow:
                    f = 1.
                    if h > H(r - 1, c) + .01: f *= 1 + m.hi
                    elif h < H(r - 1, c) - .01: f *= .74
                    elif (get(r - 1, c) or k)[0] != k[0]: f *= .88
                    if h > H(r + 1, c) + .01: f *= 1 - m.lo * .8
                    if h > H(r, c - 1) + .01: f *= 1 + m.hi * .45
                    if h > H(r, c + 1) + .01: f *= 1 - m.lo * .3
                    t[..., :3] *= f
                    if m.wear > 0 and self.rng.random() < m.wear: t[..., :3] = t[..., :3] * .4 + m.wearc * .6
                img[r * s:(r + 1) * s, c * s:(c + 1) * s] = t
        self.patches.append(np.clip(img, 0, 255)); pid = len(self.patches) - 1; groups = {}
        U = lambda c: left + c * cell; V = lambda r: top - r * cell
        def kind(r, c):
            k = get(r, c); m = self.mats[k[0]] if k else None
            return (k[1], m.glow, m.gloss) if k else None
        def add(P, n, uv, k):
            if k not in groups: groups[k] = self.group(k[0] * .6 + (along if along is not None else .2))
            P = np.array(P, float); n = np.array(n, float); uv = np.array(uv, float)
            if np.dot(np.cross(P[2] - P[0], P[3] - P[1]), n) < 0: P, uv = P[::-1], uv[::-1]
            self.quads.append(dict(bone=self._bone, group=groups[k], v=P, n=np.repeat(n[None], 4, 0), patch=pid, uv=uv, gloss=k[2], flags=F_EMISSIVE if k[1] else 0))
        o = np.array(at(0, 0, 0)); N, UX, VX = np.array(at(0, 0, 1)) - o, np.array(at(1, 0, 0)) - o, np.array(at(0, 1, 0)) - o
        fine = lambda r, c: (lambda k: k[2] if k and len(k) > 2 else H(r, c))(get(r, c))      # a third value: the height its normals pretend to have
        self.fields.append(slopes(np.array([[fine(r, c) for c in range(C)] for r in range(R)], float), left, top, cell, UX, VX)); fid = len(self.fields) - 1
        used = np.zeros((R, C), bool)
        for r in range(R):
            for c in range(C):
                k = kind(r, c)
                if used[r, c] or k is None: continue
                c1 = c + 1
                while c1 < C and not used[r, c1] and kind(r, c1) == k: c1 += 1
                r1 = r + 1
                while r1 < R and all(not used[r1, x] and kind(r1, x) == k for x in range(c, c1)): r1 += 1
                used[r:r1, c:c1] = True
                add([at(U(c), V(r1), k[0]), at(U(c1), V(r1), k[0]), at(U(c1), V(r), k[0]), at(U(c), V(r), k[0])], N, [(c * s, r1 * s), (c1 * s, r1 * s), (c1 * s, r * s), (c * s, r * s)], k); self.quads[-1]['field'] = fid
        for dr, dc in ((-1, 0), (1, 0), (0, -1), (0, 1)):         # step walls, merged along the edge
            for a in range(R if dr else C):
                b = 0; n = C if dr else R
                while b < n:
                    r, c = (a, b) if dr else (b, a); k = kind(r, c); low = H(r + dr, c + dc)
                    if k is None or low >= k[0] - self.least: b += 1; continue
                    e = b + 1
                    while e < n and kind(*((a, e) if dr else (e, a))) == k and abs(H(*((a + dr, e) if dr else (e + dr, a + dc))) - low) < .01: e += 1
                    if dr:
                        y = V(a if dr < 0 else a + 1); t = (a + .5) * s
                        add([at(U(b), y, low), at(U(e), y, low), at(U(e), y, k[0]), at(U(b), y, k[0])], VX * -dr, [(b * s, t - .2), (e * s, t - .2), (e * s, t + .2), (b * s, t + .2)], k)
                    else:
                        x = U(a if dc < 0 else a + 1); t = (a + .5) * s
                        add([at(x, V(b), low), at(x, V(e), low), at(x, V(e), k[0]), at(x, V(b), k[0])], UX * dc, [(t - .2, b * s), (t - .2, e * s), (t + .2, e * s), (t + .2, b * s)], k)
                    b = e
        return self

    def split(self, start, size):
        """cuts rectangles into cells no larger than size, so they can appear bit by bit"""
        out = []
        for q in self.quads[start:]:
            v, uv = q['v'], q['uv']; a = max(np.linalg.norm(v[1] - v[0]), np.linalg.norm(v[2] - v[3])); b = max(np.linalg.norm(v[3] - v[0]), np.linalg.norm(v[2] - v[1]))
            na, nb = max(1, math.ceil(a / size - .01)), max(1, math.ceil(b / size - .01))
            if na * nb == 1: out.append(q); continue
            mix = lambda A, i, j: (A[0] * (1 - i) + A[1] * i) * (1 - j) + (A[3] * (1 - i) + A[2] * i) * j
            for i in range(na):
                for j in range(nb):
                    k = [(i / na, j / nb), ((i + 1) / na, j / nb), ((i + 1) / na, (j + 1) / nb), (i / na, (j + 1) / nb)]
                    out.append({**q, 'v': np.array([mix(v, *x) for x in k]), 'uv': np.array([mix(uv, *x) for x in k])})
        self.quads[start:] = out

    def shells(self, centres, wide=3.4, skip=()):
        """Cuts armour that reaches around a limb into quarter shells, each a plate of its own, so that it can open like a door.
        centres: bone -> x of the limb's axis; the other cut is z = 0. The fitted under-layer stays as it is."""
        span = {}
        for q in self.quads:
            if q['flags'] & F_BASE or q['bone'] not in centres or q['bone'] in skip: continue
            a = span.setdefault(q['group'], [np.full(3, 1e9), np.full(3, -1e9)]); a[0] = np.minimum(a[0], q['v'].min(0)); a[1] = np.maximum(a[1], q['v'].max(0))
        out, made = [], {}
        def cut(q, axis, at):
            v, uv = q['v'], q['uv']; lo, hi = v[:, axis].min(), v[:, axis].max()
            if lo > at - .02 or hi < at + .02: return [q]
            t = (at - lo) / (hi - lo); e = v[1] - v[0]
            if abs(e[axis]) > 1e-6: a, b, c, d = 0, 1, 2, 3      # this axis runs along 0-1 and 3-2
            else: a, b, c, d = 0, 3, 2, 1
            if v[a][axis] > v[b][axis]: t = 1 - t
            m0, m1 = v[a] * (1 - t) + v[b] * t, v[d] * (1 - t) + v[c] * t; u0, u1 = uv[a] * (1 - t) + uv[b] * t, uv[d] * (1 - t) + uv[c] * t
            one, two, ou, tu = v.copy(), v.copy(), uv.copy(), uv.copy()
            one[b], one[c], ou[b], ou[c] = m0, m1, u0, u1; two[a], two[d], tu[a], tu[d] = m0, m1, u0, u1
            return [{**q, 'v': one, 'uv': ou}, {**q, 'v': two, 'uv': tu}]
        for q in self.quads:
            g = q['group']
            if g not in span: out.append(q); continue
            lo, hi = span[g]; cx = centres[q['bone']]; parts = [q]; key = [g, 0, 0]
            for k, axis, at in ((1, 0, cx), (2, 2, 0.)):
                if hi[axis] - lo[axis] > wide and lo[axis] < at - .6 and hi[axis] > at + .6:
                    parts = [x for y in parts for x in cut(y, axis, at)]; key[k] = 1
            for x in parts:
                c = x['v'].mean(0); K = (g, key[1] and (1 if c[0] > cx else -1), key[2] and (1 if c[2] > 0 else -1))
                if K[1:] == (0, 0): out.append(x); continue
                if K not in made:
                    o = self.groups[g][1]; self.groups.append([x['bone'], None if o is None else o + .03 * ((K[1] > 0) + 2 * (K[2] > 0))]); made[K] = len(self.groups) - 1
                x['group'] = made[K]; out.append(x)
        self.quads = out

    # ---- mirroring: copies everything created since mark() to the other side
    def mark(self): return len(self.quads)

    def mirror(self, start, rename=lambda b: b.replace('left', 'right') if 'left' in b else b):
        gm = {}
        for q in self.quads[start:]:
            b = rename(q['bone'])
            chain = []; src = q['bone']                          # a bone is always listed after the one it hangs on
            while src and rename(src) not in self.bones: chain.append(src); src = self.bones[src][1]
            for s in reversed(chain):
                p, par = self.bones[s]; self.bones[rename(s)] = ((-p[0], p[1], p[2]), rename(par) if par else None); self.order.append(rename(s))
            if q['group'] not in gm:
                self.groups.append([b, self.groups[q['group']][1]]); gm[q['group']] = len(self.groups) - 1
            f = np.array([-1, 1, 1.])
            self.quads.append({**q, 'bone': b, 'group': gm[q['group']], 'v': (q['v'] * f)[::-1], 'n': (q['n'] * f)[::-1], 'uv': q['uv'][::-1]})

    def transform(self, start, M, t=(0, 0, 0)):
        M = np.array(M, float); R = np.linalg.inv(M).T
        for q in self.quads[start:]:
            q['v'] = q['v'] @ M.T + np.array(t, float); n = q['n'] @ R.T
            q['n'] = n / (np.linalg.norm(n, axis=1, keepdims=True) + 1e-9)

    # ---- output
    def atlas(self):
        ids = sorted(range(len(self.patches)), key=lambda i: -self.patches[i].shape[0])
        area = sum((p.shape[0] + 2) * (p.shape[1] + 2) for p in self.patches)
        W = 128
        while W * W < area * 1.08 or W < max(p.shape[1] for p in self.patches) + 2: W *= 2
        while True:
            H = W // 2 if area * 1.08 < W * W / 2 else W; pos, x, y, row, ok = {}, 0, 0, 0, True
            for i in ids:
                h, w = self.patches[i].shape[:2]
                if x + w + 2 > W: x, y, row = 0, y + row, 0
                if y + h + 2 > H: ok = False; break
                pos[i] = (x + 1, y + 1); x += w + 2; row = max(row, h + 2)
            if ok: break
            if H < W: area = W * W; continue
            W *= 2; area = 0 if area < W * W / 2 else area
        img = np.zeros((H, W, 4), np.uint8)
        for i, (x, y) in pos.items():
            p = np.pad(self.patches[i], ((1, 1), (1, 1), (0, 0)), 'edge'); img[y - 1:y - 1 + p.shape[0], x - 1:x - 1 + p.shape[1]] = p.astype(np.uint8)
        return img, pos, W, H

    def finish(self):
        img, pos, W, H = self.atlas()
        for q in self.quads:
            x, y = pos[q['patch']]; h, w = self.patches[q['patch']].shape[:2]
            q['UV'] = (np.clip(q['uv'], .05, [w - .05, h - .05]) + [x, y]) / [W, H]
        self.img = img
        return self

    def save(self, meshdir, texdir):
        self.finish()
        Image.fromarray(self.img).save(f'{texdir}/{self.name}.png', optimize=True)
        suit = self.space == 'suit'
        conv = (lambda P: np.stack([P[..., 0], 24 - P[..., 1], -P[..., 2]], -1)) if suit else (lambda P: P)
        cn = (lambda N: N * [1, -1, -1]) if suit else (lambda N: N)
        reactor = np.array([0, 20.5, 2.5])
        head = dict(bones=[], quads=len(self.quads)); blob = []; first = 0
        for b in self.order:
            piv, par = self.bones[b]; pc = conv(np.array(piv))
            qs = sorted((q for q in self.quads if q['bone'] == b), key=lambda q: q['group'])
            gs = []; cur = None
            for q in qs:
                if q['group'] != cur:
                    cur = q['group']; vs = np.concatenate([k['v'] for k in qs if k['group'] == cur])
                    ce = (vs.min(0) + vs.max(0)) / 2
                    gs.append(dict(first=first, count=0, base=bool(q['flags'] & F_BASE), c=[round(float(x), 3) for x in conv(ce) - pc], order=self.groups[cur][1],
                                   nano=round(float(np.linalg.norm(ce - reactor)), 3), out=round(float(math.hypot(ce[0] - piv[0], ce[2])), 3), y=round(float(ce[1]), 3)))
                gs[-1]['count'] += 1; first += 1
                P, N = conv(q['v']) - pc, cn(q['n'])
                nano = flow(b, q['v'].mean(0)) if self.nano else q['wipe'] if 'wipe' in q else float(np.linalg.norm(q['v'].mean(0) - reactor))
                for i in range(4): blob += [*P[i], *q['UV'][i], *N[i]]
                blob += [q['gloss'], float(q['flags']), nano]
            # assembly order: inner structure first, outer plates last (0..1)
            if gs:
                o = np.array([g['order'] if g['order'] is not None else g['out'] - .08 * g['y'] for g in gs], float)
                w = o[[not g['base'] for g in gs]]; w = w if len(w) else o
                o = np.clip((o - w.min()) / (np.ptp(w) + 1e-6), 0, 1)
                for g, k in zip(gs, o): g['order'] = round(float(k), 4); [g.pop(z) for z in ('out', 'y', 'nano', 'base')]
            head['bones'].append(dict(name=b, parent=par, pivot=[round(float(x), 4) for x in pc], groups=gs))
        h = json.dumps(head, separators=(',', ':')).encode()
        with open(f'{meshdir}/{self.name}.smesh', 'wb') as f:
            f.write(b'SMSH' + struct.pack('>i', len(h)) + h + struct.pack('>i', len(blob)) + np.array(blob, '>f4').tobytes())
        return len(self.quads)


def flow(bone, p):
    """How far nanites have to run from the housing on the chest to this spot: over the front first, then around the body, down the
    limbs, and up over the head at the very end. They do not come in a straight line but in fingers."""
    x, y, z = (float(k) for k in p); s = lambda a, b, t: (lambda u: u * u * (3 - 2 * u))(min(1, max(0, (t - a) / (b - a)))); left = 1 if x > 0 else -1
    if bone in ('head', 'faceplate'):
        way, turn, seed, reach = 15.2 + .55 * max(0, y - 24) + 2.6 * s(-3, 4.5, z) * s(25, 29, y), math.atan2(x, z), 1.7, 2.4
    elif 'arm' in bone or 'hand' in bone:
        way, turn, seed, reach = 6.4 + .92 * max(0, 24.4 - y) + .8 * s(2, -2, z), math.atan2(z, abs(x) - 6), 3.1 + left, 4.4
    elif any(k in bone for k in ('leg', 'shin', 'foot', 'calf')):
        way, turn, seed, reach = 9.2 + .92 * max(0, 12.4 - y) + .8 * s(2, -2, z), math.atan2(z, abs(x) - 2), 5.9 + left, 4.4
    else:
        r = math.hypot(x, y - 20.5); way, turn, seed, reach = r + 1.1 * max(0, 2.2 - z), math.atan2(y - 20.5, x) + (.9 if z < 0 else 0), .4, 3.6 * s(3, 8, r + max(0, 2.2 - z))
    turn += .38 * math.sin(way * .55 + seed)
    ridge = .5 * math.sin(3 * turn + 2.3 * seed) + .32 * math.sin(5 * turn + 4.1 * seed + .2 * way) + .28 * math.sin(8 * turn - 1.7 * seed)
    return max(0., way - reach * .5 * ridge)


# ---------------------------------------------------------------- offline preview (tiny software rasteriser)
def render(mesh, size=(360, 560), yaw=25, pitch=8, center=(0, 16.5, 0), scale=15., pose=None, bg=(26, 30, 38), hide=(), glowpow=1.0):
    if not hasattr(mesh, 'img'): mesh.finish()
    W, H = size; col = np.zeros((H, W, 3)) + np.array(bg, float); zb = np.full((H, W), -1e9); glow = np.zeros((H, W, 3))
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    R = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    L1 = np.array([.35, .75, .65]); L1 /= np.linalg.norm(L1); L2 = np.array([-.7, .45, .3]); L2 /= np.linalg.norm(L2)
    tex = mesh.img.astype(float); TH, TW = tex.shape[:2]
    for q in mesh.quads:
        if q['bone'] in hide: continue
        P, N = q['v'], q['n']
        b = q['bone']
        while pose and b:
            if b in pose:
                piv = np.array(mesh.bones[b][0]); P = (P - piv) @ pose[b].T + piv; N = N @ pose[b].T
            b = mesh.bones[b][1]
        V = (P - np.array(center)) @ R.T; n = N @ R.T
        s = V[:, :2] * scale * [1, -1] + [W / 2, H / 2]; z = V[:, 2]
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b_, c = s[list(tri)]
            ar = (b_[0] - a[0]) * (c[1] - a[1]) - (b_[1] - a[1]) * (c[0] - a[0])
            if ar >= -1e-6: continue        # back-face
            x0, x1 = max(0, int(min(a[0], b_[0], c[0]))), min(W - 1, int(max(a[0], b_[0], c[0])) + 1)
            y0, y1 = max(0, int(min(a[1], b_[1], c[1]))), min(H - 1, int(max(a[1], b_[1], c[1])) + 1)
            if x1 < x0 or y1 < y0: continue
            yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + .5
            w0 = ((b_[0] - xx) * (c[1] - yy) - (b_[1] - yy) * (c[0] - xx)) / ar
            w1 = ((c[0] - xx) * (a[1] - yy) - (c[1] - yy) * (a[0] - xx)) / ar
            w2 = 1 - w0 - w1; w = np.stack([w0, w1, w2], -1); inside = (w > -1e-6).all(-1)
            Z = w @ z[list(tri)]; sub = zb[y0:y1 + 1, x0:x1 + 1]; vis = inside & (Z > sub)
            if not vis.any(): continue
            uv = w[vis] @ q['UV'][list(tri)]; nn = w[vis] @ n[list(tri)]; nn /= np.linalg.norm(nn, axis=1, keepdims=True) + 1e-9
            t = tex[np.clip((uv[:, 1] * TH).astype(int), 0, TH - 1), np.clip((uv[:, 0] * TW).astype(int), 0, TW - 1), :3]
            if q['flags'] & 1: out = np.clip(t * 1.0 + 40, 0, 255); glow[y0:y1 + 1, x0:x1 + 1][vis] = t
            else:
                d = np.clip(nn @ L1, 0, 1) * .6 + np.clip(nn @ L2, 0, 1) * .6 + .4
                ry = 2 * nn[:, 2] * nn[:, 1]; rx = 2 * nn[:, 2] * nn[:, 0]
                sh = np.clip((ry - .15) * 1.6, 0, 1) ** 2 * .8 + np.exp(-((ry + rx * .5 - .55) ** 2) * 60) * .5
                out = t * np.clip(d, 0, 1.0)[:, None] + (t * .55 + 60) * (sh * q['gloss'])[:, None]
                if q['gloss'] > .97:                            # a mirror: sky, horizon and ground
                    u = np.clip(ry, -1, 1)[:, None]; sky = np.array([250, 252, 255.]) * (1 - np.clip(u, 0, 1)) + np.array([92, 140, 215.]) * np.clip(u, 0, 1); env = np.where(u > .0, sky, np.array([60, 66, 60.]) * (1 + u * .5)); e = np.clip((u + .06) / .12, 0, 1); env = np.where(abs(u) < .06, sky * e + np.array([40, 44, 46.]) * (1 - e), env)
                    out = t * np.clip(d, 0, 1.0)[:, None] * .35 + env * (t / 255.) * .75 + 255 * (np.clip(nn @ L1, 0, 1) ** 60)[:, None] * .6
                glow[y0:y1 + 1, x0:x1 + 1][vis] = 0
            sub[vis] = Z[vis]; col[y0:y1 + 1, x0:x1 + 1][vis] = out
    from PIL import ImageFilter
    g = np.array(Image.fromarray(np.clip(glow, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(7)), float)
    return Image.fromarray(np.clip(col + g * 1.3 * glowpow, 0, 255).astype(np.uint8))


def rot(axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])
