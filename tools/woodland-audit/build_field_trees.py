#!/usr/bin/env python3
"""Alpha19 Fabric 26.3: exact Alpha18 in, new JAR out. javac 25 / official 26.3 classpath."""
import argparse,copy,hashlib,json,os,re,subprocess,tempfile,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2];MC=ROOT/'mc26_3/fabric/src/main';J=MC/'java';R=MC/'resources';P='dev/terraalpina/minecraft/'
CLASSES=['VillageTrees']+['tree/'+n for n in ('SilvaShape','SilvaTemplates','WoodlandTrunk','WoodlandFoliage','WoodlandTreeKeys')]
RINGS=['dev/terraalpina/mixin/DeferredRingsMixin','dev/terraalpina/mixin/DeferredRingLocateMixin','dev/terraalpina/performance/DeferredRingPositions']
SHA='2c899288f528ba122f8354c3eb1723f049627341f4b8d70396f1c0b0ed17acf1'
def main():
 ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('base',type=Path);ap.add_argument('output',type=Path);ap.add_argument('--javac',required=True,type=Path);ap.add_argument('--classpath',required=True,type=Path);a=ap.parse_args()
 if a.output.exists() or hashlib.sha256(a.base.read_bytes()).hexdigest()!=SHA:raise SystemExit('Refuse existing output or unrecognized Alpha18 fixture')
 cp=a.classpath.read_text().strip().split(os.pathsep);assert all(Path(i).exists() for i in cp)
 with tempfile.TemporaryDirectory() as td,zipfile.ZipFile(a.base) as z:
  cl=Path(td)/'classes';cl.mkdir();subprocess.run([str(a.javac.resolve()),'--release','25','-encoding','UTF-8','-proc:none','-implicit:none','-sourcepath','','-cp',os.pathsep.join([str(a.base.resolve()),*cp]),'-d',str(cl),*[str(J/(n+'.java')) for n in [*[P+x for x in CLASSES],*RINGS]]],check=True)
  river='dev/terraalpina/terrain/RiverNetwork'
  subprocess.run([str(a.javac.resolve()),'--release','21','-encoding','UTF-8','-proc:none','-implicit:none','-sourcepath','','-cp',str(a.base.resolve()),'-d',str(cl),str(J/(river+'.java'))],check=True)
  def own(n):return n.endswith('.class') and n[:-6].split('$')[0] in {river,*[P+x for x in CLASSES],*RINGS}
  overlay={f.relative_to(cl).as_posix():f.read_bytes() for f in cl.rglob('*.class')};assert all(own(n) for n in overlay)
  for f in [R/'terra_alpina.village.mixins.json',*(R/'data/terra_alpina/worldgen/feature').glob('*_field.json'),*(R/'data/terra_alpina/worldgen/feature').glob('*_stand.json'),*(R/'third_party/field_canopies').glob('*')]:overlay[f.relative_to(R).as_posix()]=f.read_bytes()
  check=json.loads(z.read('fabric.mod.json'));assert check['id']=='terra_alpina' and check['version']=='0.15.23+natural.alpha.18.deltas' and check['depends']['minecraft']=='26.3'
  base_mix=json.loads(z.read('terra_alpina.village.mixins.json'));base_mix['mixins']+=['DeferredRingsMixin','DeferredRingLocateMixin'];assert json.loads(overlay['terra_alpina.village.mixins.json'])==base_mix
  check['version']='0.15.24+natural.alpha.19.woodland_rivers';overlay['fabric.mod.json']=(json.dumps(check,indent=2,ensure_ascii=False)+'\n').encode()
  old=set(z.namelist());assert len(old)==len(z.infolist()) and not any(re.match(r'(?i)META-INF/[^/]+\.(?:SF|DSA|RSA|EC)$',n) for n in old)
  untouched={n for n in old if n not in overlay and not own(n)};temp=Path(td)/'out.jar'
  with zipfile.ZipFile(temp,'w') as dst:
   for info in z.infolist():
    if info.filename in untouched:dst.writestr(copy.copy(info),z.read(info))
   for n,b in sorted(overlay.items()):
    info=zipfile.ZipInfo(n,(1980,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;info.external_attr=0o100644<<16;dst.writestr(info,b)
  with zipfile.ZipFile(temp) as dst:
   assert dst.testzip() is None and set(dst.namelist())==untouched|overlay.keys() and all(dst.read(n)==z.read(n) for n in untouched)
   assert all(dst.read(n)==b for n,b in overlay.items()) and all(z.read(n)==dst.read(n) for n in old if (('/terrain/' in n and not own(n)) or '_clean.json' in n or '/CleanConifer' in n))
  with a.output.open('xb') as f:f.write(temp.read_bytes())
  print(f'{len(untouched)} unrelated entries byte-identical; SHA256 '+hashlib.sha256(a.output.read_bytes()).hexdigest())
if __name__=='__main__':main()
