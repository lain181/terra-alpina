#!/usr/bin/env python3
"""Build the Fabric 26.3 Deep Dark resource/class overlay; never ship game libraries.
--overlay-dir produces only changed runtime entries (no fabric.mod.json), suitable for combining with other patches."""
import copy, argparse, hashlib, json, os, subprocess, tempfile, zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
PREFIX='dev/terraalpina/minecraft/'
CLASSES=['DeepDarkProvince','AlpinaRegions']
PRES='data/terra_alpina/worldgen/world_preset/'
PRESETS=['alpine','alpine_fast','alpine_high','alpine_caves_vanilla','alpine_caves_reduced']
VER='0.15.21+natural.alpha.15.deep.dark.1'
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('--base-jar',required=True,type=Path);p.add_argument('--deps',required=True,type=Path);p.add_argument('--output',required=True,type=Path);p.add_argument('--overlay-dir',type=Path);a=p.parse_args()
 base,deps,out=a.base_jar.resolve(),a.deps.resolve(),a.output.resolve()
 if hashlib.sha256(base.read_bytes()).hexdigest()!='1049be7bec03ef00d6602662e0fcbca6d21f1d9ccd416503cd9a83dae8647757': raise ValueError('not the tested base JAR')
 if out==base or out.exists(): raise ValueError('choose a new output path')
 f=ROOT/'mc26_3/fabric/src/main'
 with tempfile.TemporaryDirectory() as tmp,zipfile.ZipFile(base) as old:
  tmp=Path(tmp);classes=tmp/'classes';classes.mkdir()
  cp=os.pathsep.join([str(base),(deps/'alpha8-classpath.txt').read_text().strip()])
  subprocess.run([str(deps/'jdk25/bin/javac'),'--release','25','-encoding','UTF-8','-proc:none','-sourcepath',str(tmp/'empty'),'-cp',cp,'-d',str(classes),*[str(f/'java'/PREFIX/(c+'.java')) for c in CLASSES]],check=True)
  overlay={x.relative_to(classes).as_posix():x.read_bytes() for x in classes.rglob('*.class')}
  assert all(n.startswith(PREFIX) and n[len(PREFIX):].split('$')[0].split('.')[0] in CLASSES for n in overlay)
  # Source is recovered across loaders. Preserve even the exact original class bytes
  # of the unaffected surface palette, codec, exterior record and their nest metadata.
  owned={PREFIX+s+'.class' for s in ('DeepDarkProvince','AlpinaRegions$Column','AlpinaRegions$Underground')}
  assert owned<=set(overlay)
  overlay={n:overlay[n] for n in owned}
  for k in PRESETS:
   n=PRES+k+'.json';o=json.loads(old.read(n));raw=(f/'resources'/n).read_bytes();new=json.loads(raw)
   assert new['dimensions']['minecraft:overworld']['generator']['biome_source']['regions']['underground'].pop('deep_dark')=='minecraft:deep_dark' and new==o,n
   overlay[n]=raw
  if a.overlay_dir:
   a.overlay_dir.mkdir(parents=True,exist_ok=False)
   for n,d in overlay.items():
    t=a.overlay_dir/n;t.parent.mkdir(parents=True,exist_ok=True);t.write_bytes(d)
  meta=json.loads(old.read('fabric.mod.json'));assert meta['id']=='terra_alpina' and meta['depends']['minecraft']=='26.3';meta['version']=VER
  overlay['fabric.mod.json']=(json.dumps(meta,ensure_ascii=False,indent=2)+'\n').encode()
  out.parent.mkdir(parents=True,exist_ok=True)
  with zipfile.ZipFile(out,'x',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as dest:
   for i in old.infolist():
    if i.filename not in overlay:dest.writestr(copy.copy(i),old.read(i))
   for n,data in sorted(overlay.items()):
    i=zipfile.ZipInfo(n,(2026,1,1,0,0,0));i.compress_type=zipfile.ZIP_DEFLATED;dest.writestr(i,data)
  with zipfile.ZipFile(out) as new:
   assert len(new.namelist())==len(set(new.namelist())) and set(new.namelist())==set(old.namelist())|set(overlay)
   assert new.testzip() is None and all(new.read(n)==d for n,d in overlay.items())
   assert all(new.read(n)==old.read(n) for n in set(old.namelist())-set(overlay))
  print(out,hashlib.sha256(out.read_bytes()).hexdigest(),len(overlay),'changed/new entries')
if __name__=='__main__':main()
