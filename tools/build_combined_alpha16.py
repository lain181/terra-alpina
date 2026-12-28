#!/usr/bin/env python3
"""Join tested, disjoint Fabric 26.3 overlays on the same exact ClassicTrees baseline.
Build the tree and Deep Dark inputs independently using their audited source build scripts.
Only their differing entries and one new manifest version are written; the game JAR is never embedded.
"""
import argparse,copy,hashlib,json,zipfile
from pathlib import Path
BASE='1049be7bec03ef00d6602662e0fcbca6d21f1d9ccd416503cd9a83dae8647757'
p=argparse.ArgumentParser(description=__doc__)
for k in ['base','trees','deep-dark','output']:p.add_argument('--'+k,type=Path,required=True)
p.add_argument('--trees-sha256',required=True);p.add_argument('--dark-sha256',required=True)
a=p.parse_args()
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
assert sha(a.base)==BASE and sha(a.trees)==a.trees_sha256 and sha(a.deep_dark)==a.dark_sha256
with zipfile.ZipFile(a.base) as b,zipfile.ZipFile(a.trees) as t,zipfile.ZipFile(a.deep_dark) as d:
 def changes(z):
  assert len(z.namelist())==len(set(z.namelist())) and z.testzip() is None
  assert set(b.namelist())<=set(z.namelist()), 'unexpected removal'
  return {n:z.read(n) for n in z.namelist() if n not in b.namelist() or z.read(n)!=b.read(n)}
 tc=changes(t);dc=changes(d)
 assert set(tc)&set(dc)=={'fabric.mod.json'}, 'conflicting runtime overlays'
 meta=json.loads(b.read('fabric.mod.json'));meta['version']='0.15.21+natural.alpha.16.spruce.deep.dark'
 updates={**tc,**dc,'fabric.mod.json':(json.dumps(meta,indent=2,ensure_ascii=False)+'\n').encode()}
 assert all(not n.startswith(('net/minecraft/', 'META-INF/versions/')) for n in updates)
 with zipfile.ZipFile(a.output,'x',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as z:
  for i in b.infolist():
   if i.filename not in updates:z.writestr(copy.copy(i),b.read(i))
  for n,v in sorted(updates.items()):
   info=zipfile.ZipInfo(n,(2026,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;info.external_attr=0o100644<<16;z.writestr(info,v)
 with zipfile.ZipFile(a.output) as z:
  assert z.testzip() is None and len(z.namelist())==len(set(z.namelist())) and set(z.namelist())==set(b.namelist())|set(updates)
  assert all(z.read(n)==(updates[n] if n in updates else b.read(n)) for n in z.namelist())
 print('tree changes',len(tc),'dark changes',len(dc),'combined',len(updates),'unchanged entries',len(set(b.namelist())-set(updates)))
print(a.output,sha(a.output))
