"""Regenerate per-world cave presets from the current standard-quality terrain palette."""
from pathlib import Path
import copy, json
root = Path(__file__).resolve().parents[1]
folder = root / 'mc26_3/fabric/src/main/resources/data/terra_alpina/worldgen/world_preset'
base = json.loads((folder/'alpine.json').read_text(encoding='utf-8'))
for mode in ('off','vanilla','reduced'):
    preset = copy.deepcopy(base)
    generator = preset['dimensions']['minecraft:overworld']['generator']
    generator['cave_mode'] = mode
    if mode == 'off':
        generator['biome_source']['regions']['underground'].pop('deep_dark', None)
    (folder/('alpine_caves_' + mode + '.json')).write_text(json.dumps(preset, ensure_ascii=False, indent=2) + chr(10), encoding='utf-8')
