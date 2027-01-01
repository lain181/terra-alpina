#!/usr/bin/env python3
"""Package only a freshly generated headless clean_native.py test save. Spawn inside the specimen grove.
This never reads or edits a player's save and does not bundle the game or either mod.
"""
import argparse,gzip,struct,zipfile,json
from pathlib import Path
from plot import Nbt
def u16s(k):
 b=k.encode();return struct.pack('>H',len(b))+b
def change(buf,tag,key,old,new):
 anchor=bytes([tag])+u16s(key);a=anchor+old
 if buf.count(a)!=1:raise ValueError('unexpected fresh fixture value: '+key)
 return buf.replace(a,anchor+new,1)
def main():
 ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('native_run',type=Path);ap.add_argument('output',type=Path);a=ap.parse_args()
 root=a.native_run/'server/spruce-plot';rows=json.loads((a.native_run/'placements.json').read_text())['placements']
 assert len(rows)==35 and all(r['placed'] for r in rows) and a.output.suffix=='.zip' and not a.output.exists()
 assert not (root/'playerdata').exists()
 level=gzip.decompress((root/'level.dat').read_bytes());original=Nbt(level).root()['Data'];assert original['LevelName']=='spruce-plot' and original['spawn']['pos']==(0,-60,0)
 ii=lambda n:struct.pack('>i',n)
 level=change(level,8,'LevelName',u16s('spruce-plot'),u16s('Terra Alpina | Clean Conifers'))
 level=change(level,3,'GameType',ii(0),ii(1));level=change(level,1,'allowCommands',bytes([0]),bytes([1]))
 level=change(level,11,'pos',struct.pack('>4i',3,0,-60,0),struct.pack('>4i',3,103,65,138))
 level=change(level,5,'pitch',struct.pack('>f',0),struct.pack('>f',-9))
 assert Nbt(level).root()['Data']['spawn']['pos']==(103,65,138)
 rules=gzip.decompress((root/'data/minecraft/game_rules.dat').read_bytes())
 for k,v,new in [('respawn_radius',10,0),('random_tick_speed',0,3)]:rules=change(rules,3,'minecraft:'+k,ii(v),ii(new))
 for k in ('spawn_mobs','advance_time','advance_weather'):rules=change(rules,1,'minecraft:'+k,bytes([1]),bytes([0]))
 assert Nbt(rules).root()['data']['minecraft:respawn_radius']==0
 clocks=gzip.decompress((root/'data/minecraft/world_clocks.dat').read_bytes());values=Nbt(clocks).root()['data'];tick=values['minecraft:overworld']['total_ticks']
 # Only the Overworld clock; use its compound name and typed child, not a global replacement.
 clocks=change(clocks,10,'minecraft:overworld',bytes([4])+u16s('total_ticks')+struct.pack('>q',tick),bytes([4])+u16s('total_ticks')+struct.pack('>q',6000))
 assert Nbt(clocks).root()['data']['minecraft:overworld']['total_ticks']==6000
 overrides={'level.dat':level,'data/minecraft/game_rules.dat':rules,'data/minecraft/world_clocks.dat':clocks}
 with zipfile.ZipFile(a.output,'x',zipfile.ZIP_DEFLATED) as z:
  for f in sorted(root.rglob('*')):
   if not f.is_file() or f.is_symlink() or f.suffix in ('.lock','.dat_old') or f.name=='chunk_tickets.dat':continue
   rel=f.relative_to(root).as_posix()
   if not (rel=='level.dat' or rel.startswith('data/') or rel.startswith('dimensions/')):raise ValueError('Unexpected fresh fixture contents: '+rel)
   raw=gzip.compress(overrides[rel],mtime=0) if rel in overrides else f.read_bytes()
   z.writestr('Terra-Alpina-Clean-Conifers/'+rel,raw)
 with zipfile.ZipFile(a.output) as z:
  assert z.testzip() is None;state=Nbt(gzip.decompress(z.read('Terra-Alpina-Clean-Conifers/level.dat'))).root()['Data'];assert state['GameType']==1 and state['allowCommands']==1
 print(a.output,a.output.stat().st_size,'bytes, creative spawn',state['spawn'])
if __name__=='__main__':main()
