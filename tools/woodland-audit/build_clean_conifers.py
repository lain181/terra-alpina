#!/usr/bin/env python3
"""Reproducible local clean spruce correction over the scoped Alpha15 ClassicTrees Fabric 26.3 JAR.
The recovered source tree is not a complete source-only Fabric project. Compile
only committed changed classes against official 26.3 dependencies, preserve all
unrelated bytecode/resources, and never write Minecraft classes into the mod.
"""
import argparse, copy, hashlib, json, os, re, subprocess, tempfile, zipfile
from pathlib import Path
BASE_COMMIT='d5955f6428a7feac2f5c941506f512152f1073f9'
BASE_DIGEST='1049be7bec03ef00d6602662e0fcbca6d21f1d9ccd416503cd9a83dae8647757'
ROOT=Path(__file__).resolve().parents[2]
S='shared-terrain/src/main/java/'; F='mc26_3/fabric/src/main/java/'; R='mc26_3/fabric/src/main/resources/'
def require(c,msg):
 if not c:raise SystemExit(msg)
def git(*args):return subprocess.check_output(['git','-C',str(ROOT),*args])
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('--base-jar',required=True,type=Path);p.add_argument('--classpath-file',required=True,type=Path);p.add_argument('--javac',required=True,type=Path);p.add_argument('--output',required=True,type=Path);p.add_argument('--access-headers',type=Path);a=p.parse_args()
 base=a.base_jar.resolve();out=a.output.resolve();require(out!=base and not out.exists() and out.parent.is_dir(),'Choose a new output file.');require(hashlib.sha256(base.read_bytes()).hexdigest()==BASE_DIGEST,'Baseline mismatch.');require(not git('status','--porcelain','--',S,F,R).strip(),'Commit source changes first.')
 source={};resources={}
 for b in git('diff','--name-only','--no-renames','-z',BASE_COMMIT,'HEAD','--',S,F,R).split(b'\0'):
  if not b:continue
  rel=b.decode();f=ROOT/rel;require(f.is_file() and not f.is_symlink(),'Unsupported deletion/rename/link: '+rel)
  if rel.startswith(R):
   dest=rel[len(R):];require(not dest.startswith('META-INF/') and not dest.endswith(('.class','.jar')),'Unsafe override: '+dest);resources[dest]=f
  elif rel.endswith('.java'):
   nm=rel[len(S) if rel.startswith(S) else len(F):];source[nm[:-5]]=ROOT/F/nm if (ROOT/F/nm).is_file() else f
  else:raise SystemExit('Unknown runtime input '+rel)
 require(source,'No Java changes.');cp=a.classpath_file.read_text().strip();paths=[Path(x) for x in cp.split(os.pathsep) if x];require(all(x.exists() for x in paths),'Missing dependency.');paths=[x for x in paths if x.resolve()!=base];prefix=[a.access_headers.resolve()] if a.access_headers else [];require(all(x.is_dir() for x in prefix),'Invalid access header directory.')
 with tempfile.TemporaryDirectory(prefix='alpina15-preview-') as td,zipfile.ZipFile(base) as old:
  t=Path(td);compiled=t/'classes';compiled.mkdir();empty=t/'empty';empty.mkdir();args=['--release','25','-proc:none','-encoding','UTF-8','-cp',os.pathsep.join(map(str,[*prefix,base,*paths])),'-sourcepath',str(empty),'-d',str(compiled),*map(str,source.values())];afile=t/'javac.args';afile.write_text('\n'.join('"'+v.replace('"','\\"')+'"' for v in args));subprocess.run([str(a.javac.resolve()),'@'+str(afile)],check=True)
  orig=set(old.namelist());require(len(orig)==len(old.namelist()),'Duplicate baseline ZIP entries.');require(not any(re.match(r'(?i)^META-INF/.*\.(SF|RSA|DSA|EC)$',n) for n in orig),'Signed JAR.');owned=lambda n:n.endswith('.class') and n[:-6].split('$',1)[0] in source
  changes={x.relative_to(compiled).as_posix():x for x in compiled.rglob('*.class')};require(all(owned(n) for n in changes),'Unexpected compiled entries.');require(all(n+'.class' in changes for n in source),'Missing top-level classes.');require(all(n.startswith('dev/terraalpina/') for n in changes),'Never bundle dependency classes.')
  meta=json.loads(old.read('fabric.mod.json'));require(meta['version']=='0.15.21+natural.alpha.15.classic_trees.1' and meta['id']=='terra_alpina' and meta['depends']['minecraft']=='26.3','Wrong baseline manifest.');newmeta={**meta,'version':'0.15.21+natural.alpha.16.clean_conifers.1'};manifest=t/'fabric.mod.json';manifest.write_text(json.dumps(newmeta,indent=2,ensure_ascii=False)+'\n');resources['fabric.mod.json']=manifest
  overrides={**changes,**resources};temp=t/'preview.jar'
  with zipfile.ZipFile(temp,'w',compression=zipfile.ZIP_DEFLATED) as z:
   for info in old.infolist():
    if not owned(info.filename) and info.filename not in overrides:z.writestr(copy.copy(info),old.read(info))
   for n,f in sorted(overrides.items()):
    info=zipfile.ZipInfo(n,(1980,1,1,0,0,0)); info.compress_type=zipfile.ZIP_DEFLATED; info.external_attr=0o100644<<16; z.writestr(info,f.read_bytes())
  with zipfile.ZipFile(temp) as z:
   require(z.testzip() is None,'ZIP CRC error.');expected={n for n in orig if not owned(n)}|set(overrides);require(set(z.namelist())==expected,'Unexpected entries.');require(all(z.read(n)==old.read(n) for n in expected-set(overrides)),'Unrelated data changed.');require(all(z.read(n)==f.read_bytes() for n,f in overrides.items()),'Override mismatch.');require(json.loads(z.read('fabric.mod.json'))==newmeta,'Manifest mismatch.');
   for k in resources:
    if k.endswith(('.json','.mcmeta')):json.loads(z.read(k).decode('utf-8-sig'))
   for ep in newmeta.get('entrypoints',{}).values():
    for spec in ep:
     v=spec if isinstance(spec,str) else spec['value'];require(v.split('::')[0].replace('.','/')+'.class' in expected,'Missing entrypoint '+v)
   print('Overlay source classes',len(source),'compiled entries',len(changes),'resources',len(resources),'unrelated entries byte-identical',len(expected-set(overrides)))
  with out.open('xb') as f:f.write(temp.read_bytes())
 print('JAR',out,'bytes',out.stat().st_size,'sha256',hashlib.sha256(out.read_bytes()).hexdigest())
if __name__=='__main__':main()
