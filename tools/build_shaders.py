"""Makes the core shaders that stand in for the game's own (terrain, entities, shadow casters) from shaders/gfx/scene: puts the shared
parts into each file, because the game cannot include files of a mod, and writes the json files that list what they need."""
import json, pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources/assets/orbitwright/shaders'
GFX, CORE = ROOT / 'gfx', ROOT / 'core'
EYE = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]


def expand(path):
    out = []
    for line in path.read_text(encoding='utf-8').split('\n'):
        if line.startswith('#include '): out.append(expand(GFX / (line[9:].strip() + '.glsl')))
        else: out.append(line)
    return '\n'.join(out)


SHADERS = {
    'terrain_solid': ('terrain', ['TAPS 6'], []),
    'terrain_mipped': ('terrain', ['TAPS 6', 'CUT 0.5'], []),
    'terrain_cutout': ('terrain', ['TAPS 6', 'CUT 0.1'], []),
    'terrain_translucent': ('terrain', ['TAPS 5', 'BLEND', 'MIRROR'], ['Scene', 'SceneDepth']),
    'terrain_low': ('terrain', ['TAPS 2'], []),
    'terrain_low_mipped': ('terrain', ['TAPS 2', 'CUT 0.5'], []),
    'terrain_low_cutout': ('terrain', ['TAPS 2', 'CUT 0.1'], []),
    'terrain_low_translucent': ('terrain', ['TAPS 2', 'BLEND'], ['Scene', 'SceneDepth']),
    'entity_lit': ('entity', ['TAPS 5', 'CUT 0.1'], []),
    'entity_plain': ('entity', ['TAPS 5', 'CUT 0.1', 'PLAIN'], []),
    'entity_metal': ('entity', ['TAPS 6', 'CUT 0.1', 'METAL'], []),
    'entity_glow': ('glow', [], []),
    'caster': ('caster', [], []),
}

for name, (base, defines, more) in SHADERS.items():
    texts = {}
    for ext, end in (('vert', 'vsh'), ('frag', 'fsh')):
        texts[end] = '#version 150\n' + ''.join(f'#define {d}\n' for d in defines) + expand(GFX / 'scene' / f'{base}.{ext}')
        (CORE / f'{name}.{end}').write_text('\n'.join([f'// made by tools/build_shaders.py' if i == 1 else l for i, l in enumerate(texts[end].split('\n')[:1] + [''] + texts[end].split('\n')[1:])]), encoding='utf-8', newline='\n')
    # only what the text really uses may be listed
    both = '\n'.join(texts.values())
    def active(text):                                       # a rough preprocessor: enough for #ifdef / #else / #endif around these names
        out, stack = [], []
        for l in text.split('\n'):
            if l.startswith('#ifdef'): stack.append(any(d.split()[0] == l.split()[1] for d in defines))
            elif l.startswith('#else'): stack[-1] = not stack[-1]
            elif l.startswith('#endif'): stack.pop()
            elif all(stack): out.append(l)
        return '\n'.join(out)
    code = active(texts['vsh']) + active(texts['fsh'])
    samplers = [s for s in re.findall(r'uniform sampler2D (\w+);', code) if len(re.findall(r'\b' + s + r'\b', code)) > 1]
    uniforms = []
    for t, u in re.findall(r'uniform (mat4|vec4|vec3|float) (\w+);', code):
        n = {'mat4': 16, 'vec4': 4, 'vec3': 3, 'float': 1}[t]
        if len(re.findall(r'\b' + u + r'\b', code)) > 1: uniforms.append({'name': u, 'type': 'matrix4x4' if t == 'mat4' else 'float', 'count': n, 'values': EYE if t == 'mat4' else [1.0] * n if u == 'ColorModulator' else [0.0] * n})
    (CORE / f'{name}.json').write_text(json.dumps({'vertex': 'ow_' + name, 'fragment': 'ow_' + name, 'samplers': [{'name': s} for s in dict.fromkeys(samplers)], 'uniforms': uniforms}, indent=1), encoding='utf-8', newline='\n')
print(len(SHADERS), 'shaders')
