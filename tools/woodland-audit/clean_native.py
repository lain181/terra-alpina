#!/usr/bin/env python3
"""Spawn all clean conifer routes and controls with Minecraft's own Fabric 26.3 feature placement.
Use only with a locally licensed official server and accepted EULA. No Minecraft files are bundled here.
Usage: clean_native.py --deps DIRECTORY --mod CANDIDATE.jar --out NEW_DIRECTORY --accept-eula [--port PORT]
The dependency directory holds the same jdk25, loader, Fabric API and MC server as build_classic_trees.py.
"""
import argparse,io,json,os,queue,re,subprocess,threading,time
from pathlib import Path
P=argparse.ArgumentParser(description=__doc__);P.add_argument('--deps',required=True,type=Path);P.add_argument('--mod',required=True,type=Path);P.add_argument('--out',required=True,type=Path);P.add_argument('--port',type=int,default=25616);P.add_argument('--accept-eula',action='store_true',required=True);a=P.parse_args()
deps=a.deps.resolve();mod=a.mod.resolve();out=a.out.resolve();out.mkdir(exist_ok=False,parents=True)
run=out/'server';run.mkdir();(run/'mods').mkdir()
for f in [mod,next(deps.glob('fabric-api-*+26.3.jar'))]:(run/'mods'/f.name).symlink_to(f)
(run/'eula.txt').write_text('eula=true\n');(run/'server.properties').write_text('level-type=minecraft:flat\nlevel-name=spruce-plot\nlevel-seed=654\nserver-port='+str(a.port)+'\nserver-ip=127.0.0.1\nonline-mode=false\nmax-players=1\nview-distance=3\nsimulation-distance=3\ngenerate-structures=false\nspawn-protection=0\nregion-file-compression=deflate\n')
cp=os.pathsep.join(map(str,[deps/'fabric-loader.jar',*sorted((deps/'fabric-libs').glob('*.jar')),deps/'server.jar']))
p=subprocess.Popen([str(deps/'jdk25/bin/java'),'-Xmx2G','-Xms512M','-cp',cp,'net.fabricmc.loader.impl.launch.knot.KnotServer','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
qq=queue.Queue()
def read():
 with (out/'server.log').open('w') as f:
  for line in p.stdout:f.write(line);f.flush();qq.put(line.rstrip())
t=threading.Thread(target=read,daemon=True);t.start()
def wait(pattern,timeout=90):
 limit=time.monotonic()+timeout
 while time.monotonic()<limit:
  if p.poll() is not None and qq.empty():raise RuntimeError(f'Server exited {p.returncode}')
  try:line=qq.get(timeout=1)
  except queue.Empty:continue
  if re.search(pattern,line):return line
 raise TimeoutError(pattern)
def cmd(line):p.stdin.write(line+'\n');p.stdin.flush()
def act(command,pattern):cmd(command);return wait(pattern)
keys=('alpine_spruce','branched_spruce','dense_spruce','young_spruce','tower_spruce','windswept_conifer','slope_conifer')
results=[]
try:
 print(wait(r'Done \(',240),flush=True)
 cmd('gamerule random_tick_speed 0')
 print(act('forceload add 0 0 223 127',r'Marked \d+ chunks|force loaded'),flush=True);time.sleep(10)
 print(act('fill 0 64 0 223 64 127 minecraft:grass_block',r'Successfully filled|blocks filled|Filled|No blocks were filled'),flush=True)
 rows=[(16,[(k,'clean') for k in keys]),(48,[(k,'clean') for k in keys]),(80,[(k,'ecology') for k in keys]),(112,[(k,'ecology') for k in ('ridge_pine','open_pine','crowned_pine')]+[(k,'botanic') for k in ('alpine_spruce','young_spruce','tower_spruce')])]
 for z,entries in rows:
  for i,(key,variant) in enumerate(entries):
   x=16+i*32;feature=f'{key}_{variant}';line=act(f'place feature terra_alpina:{feature} {x} 65 {z}',r'Placed "|Failed to place|Unknown feature|Unknown registry|Incorrect argument|Unknown or incomplete')
   results.append({'row':z,'feature':feature,'xyz':[x,65,z],'placed':'Placed "' in line,'server':line});print(line,flush=True)
 print(act('forceload add 48 128 159 223',r'Marked \d+ chunks|force loaded'),flush=True);time.sleep(6)
 print(act('fill 48 64 128 159 64 223 minecraft:grass_block',r'Successfully filled|blocks filled|Filled|No blocks were filled'),flush=True)
 for key,x,z in [('young_spruce',85,167),('dense_spruce',96,177),('alpine_spruce',108,169),('young_spruce',122,175),('tower_spruce',115,190),('dense_spruce',87,195),('slope_conifer',130,194),('branched_spruce',101,204)]:
  feature=key+'_clean';line=act(f'place feature terra_alpina:{feature} {x} 65 {z}',r'Placed "|Failed to place|Unknown feature|Unknown registry|Incorrect argument|Unknown or incomplete')
  results.append({'row':-1,'feature':feature,'xyz':[x,65,z],'placed':'Placed "' in line,'server':line});print(line,flush=True)
 print(act('save-all flush',r'Saved the game'),flush=True)
finally:
 if p.poll() is None:
  cmd('stop')
  try:p.wait(timeout=90)
  except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=15)
 t.join(timeout=3)
 (out/'placements.json').write_text(json.dumps({'server_exit':p.returncode,'placements':results},indent=2)+'\n')
assert len(results)==35 and all(r['placed'] for r in results) and p.returncode==0
