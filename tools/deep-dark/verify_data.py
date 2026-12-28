"""Cross-check actual Minecraft 26.3 feature/structure data and all six mod presets."""
import json,sys,zipfile
VANILLA=[('alpine','alpina',True),('alpine_fast','alpina',True),('alpine_high','alpina',True),('alpine_caves_vanilla','vanilla',True),('alpine_caves_reduced','reduced',True),('alpine_caves_off','off',False)]
def j(z,p):return json.loads(z.read(p))
with zipfile.ZipFile(sys.argv[1]) as m,zipfile.ZipFile(sys.argv[2]) as game:
 for n,mode,want in VANILLA:
  g=j(m,'data/terra_alpina/worldgen/world_preset/'+n+'.json')['dimensions']['minecraft:overworld']['generator'];s=g['biome_source'];und=s['regions']['underground']
  if (g.get('cave_mode','alpina'),und.get('deep_dark'))!=(mode,'minecraft:deep_dark' if want else None):raise AssertionError(n)
  print(n, mode, 'deep_dark='+str(want))
  assert s['generation']==26 and (set(und)-{'deep_dark'})=={'sunken_dunes','moss_terraces','amethyst_faults','underground_lakes','magma_calderas','variety'}
 b=j(game,'data/minecraft/worldgen/biome/deep_dark.json');f={v for vec in b['features'] for v in vec};assert {'minecraft:sculk_vein','minecraft:sculk_patch_deep_dark'}<=f
 for nm in ('sculk_vein','sculk_patch_deep_dark'):
  p=j(game,'data/minecraft/worldgen/placed_feature/'+nm+'.json');assert any(v['type']=='minecraft:biome' for v in p['placement'])
 assert j(game,'data/minecraft/worldgen/structure/ancient_city.json')['biomes']=='#minecraft:has_structure/ancient_city'
 assert 'minecraft:deep_dark' in j(game,'data/minecraft/tags/worldgen/biome/has_structure/ancient_city.json')['values']
 assert m.testzip() is None
 print('Verified vanilla deep-dark sculk placement, biome filtering and ancient-city tag.')
