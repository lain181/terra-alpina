"""Read a real Alpina save around a known forest; identify native new conifers without /place.
A marker must have 1–2 unsupported-width posts at its foot, then a straight solid log
column surrounded by spruce foliage, ending in at least two centered leaves.
"""
import argparse,json
from pathlib import Path
from plot import World
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('region',type=Path);p.add_argument('out',type=Path)
 p.add_argument('--bounds',nargs=4,type=int,default=[1488,-560,1583,-465]);a=p.parse_args();x0,z0,x1,z1=a.bounds
 world=World(a.region);out=[];full=0;wanted='minecraft:spruce_fence';log='minecraft:spruce_log';leaves='minecraft:spruce_leaves'
 def name(x,y,z):
  v=world.block(x,y,z);return v[0] if v else ''
 for cx in range(x0//16,x1//16+1):
  for cz in range(z0//16,z1//16+1):
   chunk=world.nbt(cx,cz)
   if chunk.get('Status') not in ('full','minecraft:full'):continue
   full+=1
   for sec in chunk.get('sections',[]):
    cy=sec.get('Y');palette=sec.get('block_states',{}).get('palette',[])
    if not any((s if isinstance(s,str) else s.get('id',s.get('Name',s.get(''))))==wanted for s in palette):continue
    for ly in range(16):
     for lz in range(16):
      for lx in range(16):
       x=cx*16+lx;y=cy*16+ly;z=cz*16+lz
       if not(x0<=x<=x1 and z0<=z<=z1) or name(x,y,z)!=wanted or name(x,y-1,z)==wanted:continue
       yy=y
       while name(x,yy,z)==wanted:yy+=1
       if yy-y not in (1,2):continue
       start=yy
       while name(x,yy,z)==log:yy+=1
       h=yy-start
       if h<3 or sum(name(x+dx,start,z+dz)==leaves for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))<3:continue
       top=yy
       while name(x,yy,z)==leaves:yy+=1
       if yy-top<2:continue
       out.append({'x':x,'y':y,'z':z,'height':yy-y,'bare':start-y,'vertical_logs':h,'leaf_tip':yy-top})
 data={'full_chunks':full,'bounds':a.bounds,'spruces':sorted(out,key=lambda r:(r['z'],r['x']))}
 a.out.write_text(json.dumps(data,indent=2)+'\n');print(json.dumps({'chunks':full,'trees':len(out),'first':out[:6]}))
if __name__=='__main__':main()
