"""Regenerate per-world cave presets from the current standard-quality terrain palette."""
from pathlib import Path
import copy, json
root = Path(__file__).resolve().parents[1]
folder = root / 'mc26_3/fabric/src/main/resources/data/terra_alpina/worldgen/world_preset'
base = json.loads((folder/'alpine.json').read_text(encoding='utf-8'))
for mode in ('off','vanilla','reduced'):
    preset = copy.deepcopy(base)
    preset['dimensions']['minecraft:overworld']['generator']['cave_mode'] = mode
    (folder/('alpine_caves_' + mode + '.json')).write_text(json.dumps(preset, ensure_ascii=False, indent=2) + chr(10), encoding='utf-8')
