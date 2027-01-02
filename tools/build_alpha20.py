"""Build Alpha20 alpine catchments from the pinned, user-supplied Alpha19 Fabric 26.3 JAR.
Run: python3 tools/build_alpha20.py ALPHA19.jar OUTPUT.jar --javac PATH/TO/JDK25/bin/javac.
Only mod classes/resources are repackaged; no Mojang libraries, game assets or worlds."""
from pathlib import Path
import tempfile,zipfile,hashlib,subprocess,json,argparse,copy
BASE='368aa3b2dd275ecef736c0475846a61e1db5aa464e8c65bf5e560bd6725003e3'
ROOT=Path(__file__).resolve().parents[1]
F=ROOT/'mc26_3/fabric/src/main';S=ROOT/'shared-terrain/src/main/java'
PKG='dev/terraalpina/terrain/'
NAMES='SpawnProvince BiomeClimate MaritimeMountains WorldHeightField TerrainGenerator RegionMap LandscapeEcology AtlanticReliefProfile ClimateEngine'.split()
p=argparse.ArgumentParser(description=__doc__);p.add_argument('base',type=Path);p.add_argument('output',type=Path);p.add_argument('--javac',default='javac');args=p.parse_args()
base=args.base.resolve();out=args.output.resolve()
assert out!=base and hashlib.sha256(base.read_bytes()).hexdigest()==BASE
with tempfile.TemporaryDirectory() as tmp,zipfile.ZipFile(base) as old:
 tmp=Path(tmp);sources=[F/'java'/PKG/(n+'.java') for n in NAMES]+[S/PKG/'WorldgenConfig.java']
 subprocess.run([args.javac,'--release','25','-proc:none','-encoding','UTF-8','-sourcepath',str(tmp/'empty'),'-cp',str(base),'-d',str(tmp),*map(str,sources)],check=True)
 changes={x.relative_to(tmp).as_posix():x.read_bytes() for x in tmp.rglob('*.class')}
 assert all(x.startswith(PKG) and x[len(PKG):].split('$')[0].split('.')[0] in NAMES+['WorldgenConfig'] for x in changes)
 # Compiler-inlined upper bound; same stack, locals and frame offsets at this
 # pinned instruction in AlpinaBiomeSource's exact codec. Source matches.
 codec='dev/terraalpina/minecraft/AlpinaBiomeSource.class';b=old.read(codec)
 needle=bytes.fromhex('04101cb8034213034e04');assert b.count(needle)==1
 changes[codec]=b.replace(needle,bytes.fromhex('04101db8034213034e04'))
 presets=[n for n in old.namelist() if n.startswith('data/terra_alpina/worldgen/world_preset/') and n.endswith('.json')];assert len(presets)==6
 for n in presets:
  oldp=json.loads(old.read(n));newp=json.loads((F/'resources'/n).read_bytes())
  src=oldp['dimensions']['minecraft:overworld']['generator']['biome_source']
  assert src['generation']==28;src['generation']=29;assert oldp==newp
  changes[n]=(F/'resources'/n).read_bytes()
 meta=json.loads(old.read('fabric.mod.json'));meta['version']='0.15.25+natural.alpha.20.catchments'
 changes['fabric.mod.json']=(json.dumps(meta,ensure_ascii=False,indent=2)+'\n').encode()
 names=set(old.namelist());assert len(names)==len(old.namelist())
 with zipfile.ZipFile(out,'w') as dst:
  for e in old.infolist():dst.writestr(copy.copy(e),changes.get(e.filename,old.read(e)))
  for n in sorted(changes.keys()-names):
   e=zipfile.ZipInfo(n,(2026,1,1,0,0,0));e.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(e,changes[n])
 with zipfile.ZipFile(out) as chk:
  assert chk.testzip() is None and set(chk.namelist())==names|changes.keys()
  assert all(chk.read(n)==old.read(n) for n in names-changes.keys())
 print(out.name,out.stat().st_size,hashlib.sha256(out.read_bytes()).hexdigest(),len(names-changes.keys()),'unchanged entries')
