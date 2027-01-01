#!/usr/bin/env python3
"""Independently parse saved Anvil sections (zlib or gzip). Count actual blocks only,
not palette membership. Report dry, headroom-checked standing positions over sculk.
Native fixture sets region-file-compression=deflate. Never edits the input world."""
import argparse, collections, gzip, json, math, struct, zlib
from pathlib import Path
class NBT:
 def __init__(self,b):self.b=memoryview(b);self.i=0
 def raw(self,n):
  if not 0<=n<=len(self.b)-self.i:raise ValueError('bad NBT length')
  i=self.i;self.i+=n;return self.b[i:i+n]
 def read(self,f):return struct.unpack('>'+f,self.raw(struct.calcsize('>'+f)))[0]
 def st(self):return self.raw(self.read('H')).tobytes().decode('utf8','replace')
 def value(self,t):
  if 1<=t<=6:return self.read('bhiqfd'[t-1])
  if t==7:return self.raw(self.read('i'))
  if t==8:return self.st()
  if t==9:
   et,n=self.read('B'),self.read('i')
   if not 0<=n<2000000:raise ValueError('bad list')
   return [self.value(et) for _ in range(n)]
  if t==10:
   out={}
   while (et:=self.read('B')):
    key=self.st();out[key]=self.value(et)
   return out
  if t in (11,12):
   n=self.read('i');return struct.unpack('>'+str(n)+('i' if t==11 else 'Q'),self.raw(n*(4 if t==11 else 8)))
  raise ValueError(t)
 def root(self):assert self.read('B')==10;self.st();return self.value(10)
def chunks(region):
 for path in sorted(region.glob('r.*.mca')):
  with path.open('rb') as f:
   header=f.read(4096)
   for i in range(1024):
    off=int.from_bytes(header[i*4:i*4+3],'big')
    if not off:continue
    f.seek(off*4096);length,compression=struct.unpack('>IB',f.read(5));assert 0<length<16<<20
    raw=f.read(length-1)
    root=NBT({1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[compression](raw)).root()
    if root.get('Status')=='minecraft:full':yield root
def value(p,index,minbits):
 pal=p['palette']
 if len(pal)==1:return pal[0]
 bits=max(minbits,(len(pal)-1).bit_length());per=64//bits
 return pal[(p['data'][index//per]>>(bits*(index%per)))&((1<<bits)-1)]
def name(s):return s if isinstance(s,str) else s.get('Name',s.get('id',s.get('')))
def world_report(world,orig,flat_control=False,cave_cutoff=0):
 reg=world/'dimensions/minecraft/overworld/region';assert reg.is_dir(),reg
 root=NBT(gzip.decompress((world/'data/minecraft/world_gen_settings.dat').read_bytes())).root()['data'];g=root['dimensions']['minecraft:overworld']['generator'];assert g['type']==('minecraft:flat' if flat_control else 'terra_alpina:alpine')
 counts=collections.Counter();cave_counts=collections.Counter();points={};under_points={};surface_bad=[];biome_y_range=[None,None];near=collections.Counter();full=0;tagged=0;stand=[]
 for n in chunks(reg):
  full+=1;cx=n['xPos'];cz=n['zPos'];ss={s['Y']:s for s in n['sections'] if 'block_states'in s and 'biomes'in s}
  def at(x,y,z):
   s=ss.get(y//16)
   if not s:return None
   return name(value(s['block_states'],(y%16)*256+z*16+x,4))
  def quart(x,y,z):
   s=ss.get(y//16)
   if not s:return None
   return value(s['biomes'],((y%16)//4)*16+(z//4)*4+x//4,1)
  for sy,s in ss.items():
   if 'minecraft:deep_dark' in s['biomes']['palette']:
    for i in range(64):
     if value(s['biomes'],i,1)!='minecraft:deep_dark':continue
     h=16*sy+4*(i//16)+2
     if h>=0 and not flat_control and len(surface_bad)<16:surface_bad.append([cx,sy,cz])
     tagged+=1
     biome_y_range=[h if biome_y_range[0] is None else min(biome_y_range[0],h),h if biome_y_range[1] is None else max(biome_y_range[1],h)]
   bp=s['block_states']
   if not any((name(v) or '').startswith('minecraft:sculk') for v in bp['palette']):continue
   for i in range(4096):
    st=value(bp,i,4);bn=name(st)
    if not bn or not bn.startswith('minecraft:sculk'):continue
    lx=i%16;lz=(i//16)%16;x=cx*16+lx;z=cz*16+lz;y=sy*16+i//256;c=[x,y,z]
    counts[bn]+=1
    if y<cave_cutoff:
     cave_counts[bn]+=1
     if bn not in under_points or sum((q-a)**2 for q,a in zip(c,orig))<sum((q-a)**2 for q,a in zip(under_points[bn],orig)):under_points[bn]=c
    if quart(lx,y,lz)=='minecraft:deep_dark':
     near[bn]+=1
     if bn not in points or (x-orig[0])**2+(z-orig[2])**2 < (points[bn][0]-orig[0])**2+(points[bn][2]-orig[2])**2:points[bn]=c
     if y<cave_cutoff and bn=='minecraft:sculk' and at(lx,y+1,lz) in ('minecraft:air','minecraft:cave_air') and at(lx,y+2,lz) in ('minecraft:air','minecraft:cave_air'):
      stand.append(((x-orig[0])**2+(y-orig[1])**2+(z-orig[2])**2,[x,y+1,z]))
    if bn=='minecraft:sculk_shrieker' and not isinstance(st,str):
     props=st.get('Properties',st.get('properties',{}))
     if str(props.get('can_summon')).lower()=='true':counts['summoning_shriekers']+=1
 return {'seed':root['seed'],'worldgen':g['type'],'gen':g.get('biome_source',{}).get('generation'),'cave_mode':None if flat_control else g.get('cave_mode','alpina'),'enabled_deep_dark':g.get('biome_source',{}).get('regions',{}).get('underground',{}).get('deep_dark'),'flat_control':flat_control,'full_chunks':full,'deep_dark_quarts':tagged,'quart_center_y_min_max':biome_y_range,'unexpected_surface_quarts':surface_bad,'blocks':dict(counts),'cave_count_y_below':cave_cutoff,'blocks_in_cave_y_range':dict(cave_counts),'raw_quart_inside':dict(near),'examples':points,'underground_examples':under_points,'stand_over_sculk':min(stand,default=(0,None))[1]}
if __name__=='__main__':
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('world',type=Path);p.add_argument('x',type=int);p.add_argument('y',type=int);p.add_argument('z',type=int);p.add_argument('--flat-control',action='store_true');p.add_argument('--cave-cutoff',default=0,type=int);a=p.parse_args()
 print(json.dumps(world_report(a.world,[a.x,a.y,a.z],a.flat_control,a.cave_cutoff),indent=2))
