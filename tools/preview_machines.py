import sys
from PIL import Image
from concurrent.futures import ProcessPoolExecutor
from machines import MACHINES
from meshlib import render
def one(n):
    m = MACHINES[n](); g = n == 'gantry'; sc = {'gantry': 8.4, 'gantry_arm': 12, 'charging_station': 11}.get(n, 17); c = {'gantry': (0, 40, 0), 'gantry_arm': (0, 11, 0), 'charging_station': (0, 17, 0), 'micro_missile': (0, 0, 0)}.get(n, (0, 8, 0))
    return n, render(m, size=(820, 780) if g else (390, 390), yaw=-32, pitch=18, scale=sc, center=c), len(m.quads)
if __name__ == '__main__':
    with ProcessPoolExecutor(8) as ex: r = list(ex.map(one, MACHINES))
    im = Image.new('RGB', (820 + 390 * 3, 390 * 4)); im.paste(r[0][1], (0, 0)); 
    for i, x in enumerate(r[1:]): im.paste(x[1], (820 + 390 * (i % 3), 390 * (i // 3)))
    print([(n, q) for n, _, q in r]); im.save(sys.argv[1])
