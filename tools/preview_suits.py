import sys
from concurrent.futures import ProcessPoolExecutor
from PIL import Image
from suits import SUITS
from meshlib import render
def one(a):
    n, yaw = a; m = SUITS[n](); big = n == 'mk_44'
    return n, render(m, size=(300, 480), yaw=yaw, pitch=6, scale=9.6 if big else 13.2, center=(0, 15.5 if big else 16.6, 0)), len(m.quads)
if __name__ == '__main__':
    names = sys.argv[2].split(',') if len(sys.argv) > 2 and sys.argv[2] != 'all' else list(SUITS); yaws = [float(y) for y in (sys.argv[3] if len(sys.argv) > 3 else '-28').split(',')]
    with ProcessPoolExecutor(8) as ex: r = list(ex.map(one, [(n, y) for n in names for y in yaws]))
    cols = min(5, len(r)); rows = -(-len(r) // cols); im = Image.new('RGB', (300 * cols, 480 * rows))
    for i, (n, p, q) in enumerate(r): im.paste(p, (300 * (i % cols), 480 * (i // cols))); print(n, q)
    im.save(sys.argv[1])
