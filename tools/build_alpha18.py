"""Run with Python 3 and JDK 21, arguments: Alpha17 Fabric jar, output jar."""
from pathlib import Path
import tempfile,zipfile,hashlib,sys,subprocess,json
root=Path(__file__).resolve().parents[1]
base,out=map(Path,sys.argv[1:])
assert hashlib.sha256(base.read_bytes()).hexdigest()=='afd82dd3412a775864e675cdc8a4bbf5aed9f092409f3b00fdfa924580f78354'
pkg='dev/terraalpina/terrain/'
fabric=root/'mc26_3/fabric/src/main'
sources={p.name:p for folder in [root/'shared-terrain/src/main',fabric] for p in (folder/'java'/pkg).glob('*.java')}
with tempfile.TemporaryDirectory() as tmp,zipfile.ZipFile(base) as src:
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',tmp,*sources.values()],check=True)
 overlay={}
 for name in ['WorldgenConfig','ExpandedLakes','RiverNetwork','TerrainGenerator','RegionMap']:
  for p in (Path(tmp)/pkg).glob(name+'*.class'):
   overlay[pkg+p.name]=p.read_bytes()
 # Equivalent to changing the upper bound of Codec.intRange in AlpinaBiomeSource.
 # Pinned opcode sequence of the exact Alpha17 jar. Same stack and frame offsets.
 codec='dev/terraalpina/minecraft/AlpinaBiomeSource.class'
 bound=bytes.fromhex('04101bb8034213034e04')
 assert src.read(codec).count(bound)==1
 overlay[codec]=src.read(codec).replace(bound,bound.replace(b'\x1b',b'\x1c'))
 presets=list((fabric/'resources/data/terra_alpina/worldgen/world_preset').glob('*.json'))
 assert len(presets)==6
 for p in presets:
  f=p.relative_to(fabric/'resources').as_posix()
  assert json.loads(p.read_bytes())==json.loads(src.read(f).replace(b'"generation": 27',b'"generation": 28'))
  overlay[f]=p.read_bytes()
 meta=json.loads(src.read('fabric.mod.json'))
 meta['version']='0.15.23+natural.alpha.18.deltas'
 overlay['fabric.mod.json']=(json.dumps(meta,indent=2,ensure_ascii=False)+'\n').encode()
 assert set(overlay)<=set(src.namelist())
 with zipfile.ZipFile(out,'w') as dst:
  for entry in src.infolist():
   dst.writestr(entry,overlay.get(entry.filename,src.read(entry.filename)))
 with zipfile.ZipFile(out) as dst:
  assert dst.testzip() is None
  print(len(overlay),'overlay entries, sha256',hashlib.sha256(out.read_bytes()).hexdigest())
