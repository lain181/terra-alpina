#!/usr/bin/env python3
"""Boot official Minecraft + Fabric in a *new* temporary world, forceload target, save and stop.
If --fixture is given, copy ONLY an initialized disposable level.dat (not chunks, user data
or generator files); compile the actual packaged preset as NBT into world_gen_settings.dat.
This avoids a cold spawn search while testing the installed generator with all structures on."""
import argparse, gzip, json, os, queue, re, shutil, signal, struct, subprocess, threading, time, zipfile
from pathlib import Path
def st(x):b=x.encode('utf8');return struct.pack('>H',len(b))+b
def tag(n,t,x):return bytes([t])+st(n)+payload(t,x)
def payload(t,x):
 if t==1:return struct.pack('>b',x)
 if t==3:return struct.pack('>i',x)
 if t==4:return struct.pack('>q',x)
 if t==8:return st(x)
 if t==10:
  return b''.join(tag(n,10 if isinstance(v,dict) else 8 if isinstance(v,str) else 3,v) for n,v in x.items())+bytes(1)
 raise ValueError(t)
def genmeta(preset,seed,structures=True):
 body=b''.join([tag('bonus_chest',1,0),tag('seed',4,seed),tag('generate_structures',1,int(structures)),tag('dimensions',10,preset['dimensions'])])+bytes(1)
 return bytes([10,0,0,10])+st('data')+body+tag('DataVersion',3,5023)+bytes(1)
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('jar',type=Path);p.add_argument('deps',type=Path);p.add_argument('run',type=Path);p.add_argument('x',type=int);p.add_argument('y',type=int);p.add_argument('z',type=int);p.add_argument('--port',default=25629,type=int);p.add_argument('--seed',default=12345,type=int);p.add_argument('--radius',default=24,type=int);p.add_argument('--fixture',type=Path);p.add_argument('--preset',default='alpine');p.add_argument('--no-structures',action='store_true',help='test natural cave decoration unambiguously, without ancient-city pieces');p.add_argument('--diagnostics',action='store_true');p.add_argument('--elevated-control',action='store_true',help='put controlled cave floor at Y=16, inside FlatLevelSource native feature-height range');p.add_argument('--flat-cave-fixture',action='store_true',help='CONTROL: vanilla flat natural decoration of a pre-shaped cave in the real Deep Dark biome (not Alpina terrain)');a=p.parse_args()
 jar=a.jar.resolve();dep=a.deps.resolve();run=a.run.resolve();run.mkdir(parents=True,exist_ok=False)
 mods=run/'mods';mods.mkdir()
 if a.flat_cave_fixture and a.fixture:raise SystemExit('Flat control requires a clean world; do not supply a level.dat.')
 shutil.copyfile(jar,mods/jar.name);shutil.copyfile(dep/'fabric-api.jar',mods/'fabric-api.jar')
 name='test-world';world=run/name
 if a.fixture:
  world.mkdir();shutil.copyfile(a.fixture,world/'level.dat')
  dest=world/'data/minecraft/world_gen_settings.dat';dest.parent.mkdir(parents=True)
  with zipfile.ZipFile(jar) as j:preset=json.loads(j.read(f'data/terra_alpina/worldgen/world_preset/{a.preset}.json'))
  dest.write_bytes(gzip.compress(genmeta(preset,a.seed,not a.no_structures)))
 (run/'eula.txt').write_text('eula=true\n');(run/'server.properties').write_text(f'level-name={name}\nlevel-type=terra_alpina\\:{a.preset}\nlevel-seed={a.seed}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nmax-players=1\nview-distance=3\nsimulation-distance=3\ngenerate-structures={str(not a.no_structures).lower()}\nregion-file-compression=deflate\nspawn-protection=0\nmax-tick-time=-1\npause-when-empty-seconds=-1\n')
 if a.flat_cave_fixture:
  # Leave a ten-block high AIR stratum surrounded by deepslate. Real vanilla features must generate
  # the sculk blocks themselves. Features=True; structures off. No player edits, place or fill.
  settings={'features':True,'lakes':False,'biome':'minecraft:deep_dark','structure_overrides':[],
            'layers':[{'block':'minecraft:bedrock','height':1},{'block':'minecraft:deepslate','height':80 if a.elevated_control else 29},
                      {'block':'minecraft:air','height':12},{'block':'minecraft:deepslate','height':22},
                      {'block':'minecraft:stone','height':63},{'block':'minecraft:grass_block','height':1}]}
  path=run/'server.properties';text=path.read_text().replace(f'level-type=terra_alpina\\:{a.preset}','level-type=minecraft:flat').replace('generate-structures=true','generate-structures=false')
  path.write_text(text+'generator-settings='+json.dumps(settings,separators=(',',':'))+'\n')
 # Reuse only bundled artifacts from the verified Minecraft server download.
 cp=os.pathsep.join([str(dep/'fabric-loader.jar'),str(dep/'fabric-libs/*'),str(dep/'server.jar')])
 proc=subprocess.Popen([str(dep/'jdk25/bin/java'),'-XX:ActiveProcessorCount=3','-Xmx2100m','-cp',cp,'net.fabricmc.loader.impl.launch.knot.KnotServer','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
 q=queue.Queue()
 if a.diagnostics:
  def diagnostic():
   time.sleep(55)
   if proc.poll() is None:proc.send_signal(signal.SIGQUIT)
  threading.Thread(target=diagnostic,daemon=True).start()
 def read():
  with (run/'console.log').open('w') as f:
   for l in proc.stdout:f.write(l);f.flush();q.put(l)
  q.put(None)
 threading.Thread(target=read,daemon=True).start()
 def send(s):proc.stdin.write(s+'\n');proc.stdin.flush();print('CMD',s,flush=True)
 def wait(pat,seconds):
  t=time.monotonic()+seconds
  while time.monotonic()<t:
   try:l=q.get(timeout=1)
   except queue.Empty:continue
   if l is None:raise RuntimeError('Server ended with '+str(proc.poll()))
   if re.search(pat,l):print(l.strip(),flush=True);return l
  raise TimeoutError(pat)
 try:
  wait(r'Done \(',720);x,y,z=a.x,a.y,a.z;d=a.radius
  send(f'forceload add {x-d} {z-d} {x+d} {z+d}');wait(r'force loaded|Marked \d+ chunks|already',720)
  t=time.monotonic()+420
  while time.monotonic()<t:
   # Predicate, not chunk request: wait for actual full completion.
   send(f'execute if loaded {x} {y} {z} run say TEST_CHUNK_READY')
   try:wait(r'\[Server\] TEST_CHUNK_READY',12);break
   except TimeoutError:pass
  else:raise TimeoutError('full chunk')
  send(f'execute if biome {x} {y} {z} minecraft:deep_dark run say ACTUAL_DEEP_DARK')
  if a.preset!='alpine_caves_off':wait(r'\[Server\] ACTUAL_DEEP_DARK',30)
  else:
   send(f'execute unless biome {x} {y} {z} minecraft:deep_dark run say OFF_NO_DEEP_DARK');wait(r'\[Server\] OFF_NO_DEEP_DARK',30)
  if not a.flat_cave_fixture:
   send(f'execute unless biome {x} 80 {z} minecraft:deep_dark run say SURFACE_OK');wait(r'\[Server\] SURFACE_OK',30)
  send('save-all flush');wait('Saved the game',180)
 finally:
  if proc.poll() is None:
   send('stop')
   try:proc.wait(timeout=180)
   except subprocess.TimeoutExpired:proc.terminate();proc.wait(timeout=15)
  print('server exit',proc.returncode,flush=True)
 if proc.returncode:raise RuntimeError(proc.returncode)
if __name__=='__main__':main()
