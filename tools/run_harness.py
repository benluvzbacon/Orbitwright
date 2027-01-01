"""Runs harness scenarios in the installed Fabric 1.21.1 client with an isolated game folder. Usage: run_harness.py <cache dir> <scenario>... [--keep]"""
import json, os, re, shutil, subprocess, sys, time, pathlib

CACHE = pathlib.Path(sys.argv[1]); ROOT = pathlib.Path(__file__).resolve().parent.parent
MC = pathlib.Path(os.environ['APPDATA']) / '.minecraft'; VERSION = 'fabric-loader-0.19.5-1.21.1'


def java_home():
    """The java.exe on the PATH may be a mere launcher; stopping that would leave the game running."""
    if os.environ.get('JAVA_HOME'): return pathlib.Path(os.environ['JAVA_HOME'])
    return pathlib.Path(re.search(r'java\.home = (.+)', subprocess.run(['java', '-XshowSettings:properties', '-version'], capture_output=True, text=True).stderr)[1].strip())


def libraries(vid):
    j = json.load(open(MC / 'versions' / vid / f'{vid}.json')); out = {}
    if 'inheritsFrom' in j: out.update(libraries(j['inheritsFrom'])[0])
    for l in j['libraries']:
        rules = l.get('rules')
        if rules and not any(r['action'] == 'allow' and r.get('os', {}).get('name', 'windows') == 'windows' for r in rules): continue
        g, a, v, *c = l['name'].split(':')
        path = l.get('downloads', {}).get('artifact', {}).get('path') or f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}{'-' + c[0] if c else ''}.jar"
        if c and ('arm64' in c[0] or 'x86' in c[0]): continue
        out[(g, a, *c)] = MC / 'libraries' / path
    return out, j


def launch(name):
    game = CACHE / 'run' / name; keep = '--keep' in sys.argv
    if game.exists() and not keep: shutil.rmtree(game)          # only ever our own test folder
    world = CACHE / 'worlds' / name                          # a world made earlier, for example by an older version
    if world.exists() and not keep: shutil.copytree(world, game / 'saves' / 'legacy')
    (game / 'mods').mkdir(parents=True, exist_ok=True); out = CACHE / 'shots'; out.mkdir(exist_ok=True)
    for f in out.glob(name + '*'):
        if f.stem == name or f.stem.startswith(name + '_'): f.unlink()
    # 'installed' reads the user's own mods folder in place; everything it writes still goes to the test folder
    if name == 'installed': extra = ['-Dfabric.modsFolder=' + str(MC / 'mods'), '-Dfabric.addMods=' + str(ROOT / 'build/harness/harness.jar')]
    else:
        extra = []
        for m in (pathlib.Path(os.environ.get('OW_JAR', ROOT / 'build/libs/StarkSolutions-1.21.1.jar')), pathlib.Path(os.environ.get('OW_HARNESS', ROOT / 'build/harness/harness.jar')), MC / 'mods/fabric-api-0.116.17+1.21.1.jar'): shutil.copy2(m, game / 'mods')
        # worlds from before version 2 need the private add-on
        if world.exists() and (ROOT / 'build/legacy/Orbitwright-OldWorlds.jar').exists(): shutil.copy2(ROOT / 'build/legacy/Orbitwright-OldWorlds.jar', game / 'mods')
    (game / 'options.txt').write_text('version:3955\npauseOnLostFocus:false\nonboardAccessibility:false\ntutorialStep:none\nskipMultiplayerWarning:true\nrenderDistance:8\nsimulationDistance:6\nguiScale:3\nsoundCategory_master:0.02\nmaxFps:60\nenableVsync:false\njoinedFirstServer:true\nautosaveIndicator:false\nfullscreen:false\ntelemetryOptInExtra:false\n')
    libs, _ = libraries(VERSION)
    cp = os.pathsep.join(str(p) for p in [*libs.values(), MC / 'versions/1.21.1/1.21.1.jar'])
    java = str(java_home() / 'bin/java.exe')
    args = [java, '-Xmx2G', '-Dow.scenario=' + name, '-Dow.out=' + str(out), '-Djava.io.tmpdir=' + str(CACHE / 'tmp'), '-Dorg.lwjgl.system.SharedLibraryExtractPath=' + str(CACHE / 'tmp/lwjgl'), '-DFabricMcEmu=net.minecraft.client.main.Main', *extra, '-cp', cp,
            'net.fabricmc.loader.impl.launch.knot.KnotClient', '--username', 'Wingman' if name.endswith('_guest') else 'TestPilot', '--version', VERSION, '--gameDir', str(game), '--assetsDir', str(MC / 'assets'), '--assetIndex', '17', '--uuid', '0' * 32, '--accessToken', '0', '--userType', 'legacy', '--width', '1280', '--height', '720']
    log = open(CACHE / 'shots' / f'{name}.log', 'w', encoding='utf-8')
    return name, subprocess.Popen(args, cwd=game, stdout=log, stderr=subprocess.STDOUT), time.time()


procs = []
try:
    for n in sys.argv[2:]:
        if not n.startswith('--'): procs.append(launch(n))
except Exception:
    for _, p, _ in procs: p.kill()                           # leave no client behind when one of them cannot start
    raise
bad = 0
for name, p, t0 in procs:
    rep = CACHE / 'shots' / f'{name}.json'
    while p.poll() is None:
        late = rep.exists() and time.time() - rep.stat().st_mtime > 25
        if late or time.time() - t0 > int(os.environ.get('OW_LIMIT', 330)):                   # the script is done but the game does not close, or it is stuck: keep what every thread is doing
            jstack = java_home() / 'bin/jstack.exe'
            for i in range(2):
                with open(CACHE / 'shots' / f'{name}_threads{i}.txt', 'w') as f: subprocess.run([str(jstack), '-l', str(p.pid)], stdout=f, stderr=subprocess.STDOUT)
                time.sleep(2)
            p.kill(); p.wait(); print(name, 'DID NOT CLOSE' if late else 'TIMEOUT', 'stopped, see', f'{name}_threads0.txt'); bad += 1
        time.sleep(.3)
    if rep.exists():
        r = json.load(open(rep, encoding='utf-8')); print(f"{name}: {r['passed']} passed, {r['failed']} failed, error={r['error']}, {time.time() - t0:.0f}s, exit {p.returncode}")
        for c in r['checks']:
            if not c['ok'] or '--all' in sys.argv: print('  ', 'ok  ' if c['ok'] else 'FAIL', c['check'], '|', c['detail'][:300])
        bad += r['failed'] + bool(r['error'])
    else: print(name, 'NO REPORT, exit', p.returncode); bad += 1
sys.exit(bool(bad))
