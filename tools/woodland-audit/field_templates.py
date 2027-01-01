#!/usr/bin/env python3
"""Bake original species-specific crown studies + foliage studies of 6 licensed Orchard birches.
Usage: python field_templates.py PATH_TO_ORCHARD OUTPUT_JAVA. No world or assets loaded at runtime.
"""
import base64,collections,hashlib,math,random,sys
from pathlib import Path
from clean_templates import blocks
ORCHARD_REV='2da5eaa20a601ca17eeb28868d8953c1ef111cea'
# Strict names and source object hashes verified against the pinned upstream tree.
DONORS={'BIRCH':['birchtree9','birchtree10','forestbirch3'],'BENT_BIRCH':['oldbirch6','oldbirch8','birchtree12']}
OBJECT_IDS={'birchtree9': '2dc2a2360ab5780f07fee3bc07b19ef9287cec63', 'birchtree10': '6c050b3632b019df5b5ebaddbcd9ade888188581', 'forestbirch3': '4dc33bf21487236f76e7b895947199204fa049c1', 'oldbirch6': '94093db033e84bde16733aed521b0eec28703d37', 'oldbirch8': 'd5d32c89ea18bc64d77d040a84fdc3ace64b389b', 'birchtree12': 'a67026ff6cdd6feb88a0034ab5664c23fb23e6ac'}
SCALES={'BIRCH':[4,5,5],'BENT_BIRCH':[4,5,5]}
# The following non-birch studies are original work. Centres describe foliage, never woody spokes.
# Local y is normalized 0..1. Each lobe is (x,y,z, half-width, relative height, half-depth).
BASE={
 'RIDGE_PINE':[(0,.77,0,3.8,.26,3.2),(-2.2,.53,.9,2.4,.15,2.1),(1.6,.38,-1.7,2.2,.135,2.1),(.4,.13,1.6,1.8,.11,1.6)],
 'OPEN_PINE':[(-.7,.76,-.8,3.8,.21,3.1),(2.3,.66,.9,2.5,.19,2.6),(-2.3,.48,1.7,2.1,.15,2.0),(.9,.26,-2.1,2.2,.14,2.4),(-1,.11,.5,1.3,.10,1.5)],
 'CROWNED_PINE':[(-2,.75,.3,2.7,.24,2.5),(1.1,.80,.4,3.4,.20,3.3),(.2,.48,-2.1,2.2,.19,2.4),(-1.3,.24,1.8,2.7,.14,1.8),(2,.18,-.4,1.8,.10,1.6)],
 'VILLAGE_PINE':[(0,.76,0,2.8,.24,2.2),(-1,.52,1,1.8,.17,1.6),(.6,.24,-1.1,1.6,.15,1.5)],
 'ASPEN':[(.2,.71,.3,2.35,.28,2.15),(.3,.51,-.25,3.05,.34,2.55),(-.85,.31,.55,2.05,.23,1.85),(1.35,.23,-.5,1.5,.15,1.4)],
 'POPLAR':[(.1,.74,.1,1.45,.27,1.35),(.3,.46,.1,2.0,.37,1.9),(-.35,.20,-.26,1.55,.18,1.55)],
 'OAK':[(0,.63,0,3.5,.34,3.5),(-2.2,.42,.8,2.8,.30,2.6),(1.7,.62,-1.6,2.9,.33,2.7),(1.2,.27,2.2,2.5,.21,2.4),(-1.2,.18,-1.7,2,.15,1.9)],
 'MAPLE':[(.1,.69,.1,3.0,.32,2.7),(-1.4,.48,-.9,2.7,.3,2.4),(1.5,.45,1.6,2.6,.28,2.6),(1.3,.24,-1.5,2.2,.18,1.9),(-1.4,.18,1.2,2.1,.15,1.75)]
}
NX=11;SIDE=((1,0),(-1,0),(0,1),(0,-1))
def dist(p):return abs(p[0])+abs(p[1])
def rnd(x):return math.floor(x+.5)
def birch(folder,name,r,bent):
 p=folder/'orchard-config/nbt'/(name+'.nbt');raw=p.read_bytes()
 if hashlib.sha1(f'blob {len(raw)}\0'.encode()+raw).hexdigest()!=OBJECT_IDS[name]:raise ValueError('Not pinned Orchard asset '+name)
 c=blocks(p);wood=collections.Counter((x,z) for (x,y,z),k in c.items() if k.endswith(('_wood','_log')));cx,cz=wood.most_common(1)[0][0]
 pts={(x-cx,y,z-cz) for (x,y,z),k in c.items() if k.endswith('_leaves')};lo=min(y for x,y,z in pts);hi=max(y for x,y,z in pts)
 scl=min(1.,r/max(max(abs(x),abs(z)) for x,y,z in pts));rows=[]
 for y in range(lo,hi+1):
  # Preserve lower draping contours, white stem, tilted envelope of the older birch.
  rr={(rnd(x*scl),rnd(z*scl)) for x,yy,z in pts if yy==y}
  rows.append({p for p in rr if dist(p)<=6})
 return rows
def blobs(name,j):
 rng=random.Random(63231+941*j+sum(map(ord,name)));n=19
 if name in ('LARCH','GOLD_LARCH'):
  lob=[]
  for k in range(9):
   t=.06+k*.107;ra=(2.65 if name=='LARCH' else 3.05)*(1-t)**.60+.5;theta=.65+j*.55+k*2.35
   lob.append((math.cos(theta)*ra*.56,t, math.sin(theta)*ra*.56,ra,.07+(.025 if k>5 else 0),ra*.83))
   if k%2==0 and k<7:lob.append((-math.cos(theta)*ra*.65,t+.035,-math.sin(theta)*ra*.65,ra*.68,.057,ra*.68))
 else:lob=list(BASE[name])
 if 'PINE' in name and name!='VILLAGE_PINE':
  # Two distinct floor plans in addition to the basic portrait: a split upper head and a lower storm flag.
  if j==1:
   lob=[(cx+.95*cy,cy,cz,rx*.92,ry*.87,rz*.95) for cx,cy,cz,rx,ry,rz in lob]
   lob += [(-2.8,.80,-1.2,2.1,.115,1.8)]
  elif j==2:
   lob=[(cx*.77-.8*cy,cy,cz+.65*(1-cy),rx,ry,rz) for cx,cy,cz,rx,ry,rz in lob]
   lob += [(3.1,.33,-.55,1.8,.12,1.4)]
 elif name in ('OAK','MAPLE'):
  if j==1:lob += [(-2,.18,2,2.2,.13,1.9)];lob=[(cx+cy*.65,cy,cz,rx,ry,rz) for cx,cy,cz,rx,ry,rz in lob]
  if j==2:lob=[(cx,cy-(.13 if i==1 else 0),cz-.4,rx*(1.13 if i>0 else .86),ry,rz) for i,(cx,cy,cz,rx,ry,rz) in enumerate(lob)]
 elif name=='ASPEN' and j==2:
  lob=[(cx+.7*cy,cy,cz,rx*.83,ry,rz*.94) for cx,cy,cz,rx,ry,rz in lob]

 lob=[(cx+rng.uniform(-.26,.26),cy+rng.uniform(-.024,.024),cz+rng.uniform(-.25,.25),rx*rng.uniform(.91,1.11),ry*rng.uniform(.92,1.10),rz*rng.uniform(.93,1.08)) for cx,cy,cz,rx,ry,rz in lob]
 out=[]
 for k in range(n):
  t=k/(n-1);row=set()
  for z in range(-5,6):
   for x in range(-5,6):
    if dist((x,z))>6 or (name=='VILLAGE_PINE' and max(abs(x),abs(z))>3):continue
    for ci,(cx,cy,cz,rx,ry,rz) in enumerate(lob):
     score=((x-cx)/rx)**2+((t-cy)/ry)**2+((z-cz)/rz)**2
     wig=.09*math.sin(1.7*x-.9*z+j+ci)+.065*math.sin(.9*x+2*z+t*9)
     if score<1+wig:row.add((x,z));break
  out.append(row)
 return out
# Full-canopy revision: morphology comes from large *continuous* growth volumes, not
# isolated tufts or single-cell noise. Match the accepted spruces' low shoulders and concealed
# leader, without making birches or aspens into cones. Their summit and skirt remain distinct.
PROFILES={
 'RIDGE_PINE':(3.35,3.7,3.45,3.8,3.35,3.20,2.9,2.20,1.40),
 'OPEN_PINE':(3.40,3.8,3.75,3.95,4.05,3.80,3.55,3.10,1.90),
 'CROWNED_PINE':(3.80,4.3,3.85,4.2,3.85,4.0,3.7,3.10,1.85),
 'VILLAGE_PINE':(2.35,2.75,2.60,2.8,2.65,2.70,2.45,1.80,1.25),
 'BIRCH':(2.3,3.35,3.85,4.15,4.0,3.75,3.15,2.30,1.45),
 'BENT_BIRCH':(2.55,3.5,4.1,3.9,4.15,3.6,3.0,2.25,1.40),
 'ASPEN':(2.25,2.9,3.45,3.65,3.7,3.45,3.00,2.15,1.35),
 'POPLAR':(1.95,2.55,2.95,3.10,3.10,2.9,2.55,1.85,1.20),
 'LARCH':(3.0,3.6,3.3,3.2,2.8,2.65,2.2,1.55,1.1),
 'GOLD_LARCH':(3.3,3.9,3.55,3.4,3.1,2.75,2.3,1.75,1.1),
 'OAK':(2.8,4.00,4.4,4.6,4.55,4.4,4.0,3.3,1.9),
 'MAPLE':(2.55,3.8,4.30,4.35,4.25,4.0,3.40,2.6,1.55)}
def reference_whorls():
 import re
 java=Path(__file__).resolve().parents[2]/'mc26_3/fabric/src/main/java/dev/terraalpina/minecraft/tree/CleanConiferTemplates.java'
 acc=[]
 for code in re.findall(r'Base64.getDecoder\(\).decode\("([^"]+)"\)',java.read_text()):
  dat=base64.b64decode(code);acc.append([{(x,z) for x in range(-5,6) for z in range(-5,6) if (int.from_bytes(dat[y:y+16],'little')>>((z+5)*11+x+5))&1} for y in range(0,len(dat),16)])
 assert len(acc)==13
 return acc
def full_crown(name, rows, j, spruce):
 # Profiles set the scale of irregular overlapping growth fans. The exterior changes every few
 # layers: merely lowering the topiary-sized cylinder hides logs but does not produce a tree.
 prof=PROFILES[name];n=23;out=[];phase=(.49,1.83,-.75)[j]
 pine='PINE' in name;larch='LARCH' in name;bir='BIRCH' in name;dec=not(pine or larch)
 if pine or larch:
  prof={'RIDGE_PINE':(3.55,3.8,3.30,3.65,3.05,3.05,2.4,1.55,.65),
        'OPEN_PINE':(3.5,4.0,3.60,3.9,3.3,3.15,2.75,2.05,.82),
        'CROWNED_PINE':(3.9,4.5,3.65,4.15,3.45,3.5,2.95,2.15,.84),
        'VILLAGE_PINE':(2.45,2.8,2.30,2.6,2.25,2.05,1.75,1.20,.60),
        'LARCH':(3.2,3.65,3.2,3.0,2.8,2.45,2.0,1.35,.55),
        'GOLD_LARCH':(3.6,3.95,3.4,3.2,2.9,2.55,2.10,1.50,.65)}[name]
 study=spruce[(9,7,10)[j]];source=list(rows)
 while len(source)>3 and not(source[0]-{(0,0)}):source=source[1:]
 while len(source)>3 and not(source[-1]-{(0,0)}):source=source[:-1]
 for k in range(n):
  t=k/(n-1);tt=t*(len(prof)-1);idx=min(len(prof)-2,int(tt));rad=prof[idx]+(prof[idx+1]-prof[idx])*(tt-idx)
  raw=source[rnd(t*(len(source)-1))];lower=study[rnd(t*(len(study)-1))];row=set()
  bend=.74 if name=='BENT_BIRCH' else .58 if bir or pine else .44
  cx=bend*math.sin(phase+t*4)+(.9*t if bir and name=='BENT_BIRCH' else .3*t if pine else 0)
  cz=.42*math.cos(phase+t*3.6)
  for z in range(-5,6):
   for x in range(-5,6):
    if abs(x)+abs(z)>6:continue
    xx=x-cx;zz=z-cz;ang=math.atan2(zz,xx);radial=math.hypot(xx,zz)
    w=rad*(1+.13*math.cos(3*ang+phase+t*1.1)+.10*math.sin(2*ang-phase+t*1.55))
    if pine or larch:
     # Broad conifer wings overlap asymmetrically. A sector can be in deep shade while the
     # opposite wing reaches far out. Exposed margins dip and climb by several blocks.
     wave=math.cos(t*math.tau*(3.25 if pine else 4.35)+1.08*math.sin(ang*2.15+phase)+.43*math.cos(ang*3.0-t*2)+phase)
     w+=(1.08 if pine else 1.18)*wave*(1-.46*t)+.56*math.sin(4*ang+t*1.4+phase)
     # Keep an asymmetric glimpse of the inner crown between two lower fans.
     w-=.95*max(0,math.cos(ang-phase-1.6*t))**2*max(0,math.cos(2.8*math.pi*t-.45))
     # Only a shoulder of the borrowed whorl goes through; never paste whole disks on top of
     # one another. Keep the high rising edge of Scots pine rather than a blunt round head.
     contribution=(.45 if (x,z) in lower else -.23)+(.30 if (x,z) in raw and t<.82 else 0)
     w+=contribution
    else:
     # Large jagged shoulders, not a row of concentric ovals. Retain the distinct exposed leaf
     # contours on each of the measured birches; draping lobes occupy specific compass sectors.
     w+=.73*math.cos(3*ang+phase+t*4.4)+.48*math.sin(t*10+ang*2.1)
     if bir:w+=.57*math.cos(3*ang+phase+t*.82)+(.68 if (x,z) in raw else -.19)
     if name in ('ASPEN','POPLAR'):w+=.46*math.cos(t*11.7+ang*2.4+phase)
     if (x,z) in raw and not bir:w+=.36
    # Lower edges sweep diagonally up around the stem. One side stays low; the opposite
    # opens by a few blocks. This avoids the flat skirt and cut-bottom cylinder of v1.
    shoulder=(1+math.cos(ang*2+phase+.62*math.sin(ang*3+t)))*.5
    if k<5:
     w-=max(0,1-k/5)*shoulder*(2.15 if pine or bir else 1.65)
     w-=.65*(1-k/5)
    if radial<=w:row.add((x,z))
  if name=='VILLAGE_PINE':row={p for p in row if max(map(abs,p))<=3}
  out.append({p for p in row if dist(p)<=6 and max(map(abs,p))<=5})
 return out
def support(row,prev,nxt):
 # Within each horizontal slice build shortest leaf paths inward; never exceed vanilla's six steps.
 # Do not fill the empty space between separate outer lobes.
 out={(0,0)}
 for p in sorted(row,key=lambda a:(dist(a),a)):
  if dist(p)>6:continue
  path=[]
  while p not in out:
   path.append(p);opts=[(p[0]+x,p[1]+z) for x,z in SIDE if dist((p[0]+x,p[1]+z))<dist(p)]
   p=min(opts,key=lambda q:(q not in row,q not in out,q not in prev,q not in nxt,max(map(abs,q)),q))
  out.update(path)
 return out
def bake(rows):
 while len(rows)>2 and len(rows[0]-{(0,0)})==0:rows=rows[1:]
 while len(rows)>2 and len(rows[-1]-{(0,0)})==0:rows=rows[:-1]
 # A real vanilla log supports each working layer, so wrap its four sides in foliage where the
 # donor only has a dangling shoot. This is interior greenery, not a row of exposed full log blocks.
 rows=[r|set(SIDE) for r in rows]
 rows=rows+[{(0,0)}] # Reserve a genuine leaf-only bud.
 data=b''.join(sum(1<<((z+5)*11+x+5) for x,z in support(r,rows[max(0,k-1)],rows[min(k+1,len(rows)-1)])).to_bytes(16,'little') for k,r in enumerate(rows))
 return base64.b64encode(data).decode('ascii')
def main():
 folder,output=map(Path,sys.argv[1:]);items=[];groups=[];spruce=reference_whorls()
 for name in ['RIDGE_PINE','OPEN_PINE','CROWNED_PINE','VILLAGE_PINE','BIRCH','BENT_BIRCH','ASPEN','POPLAR','LARCH','GOLD_LARCH','OAK','MAPLE']:
  for j in range(3):
   if name in DONORS:
    ident=DONORS[name][j];rows=birch(folder,ident,SCALES[name][j],name=='BENT_BIRCH')
   else:ident='original '+name+' '+str(j+1);rows=blobs(name,j)
   items.append((ident,bake(full_crown(name,rows,j,spruce))))
 lines=['package dev.terraalpina.minecraft.tree;', '', 'import java.util.Base64;', '', '/** Baked offline; see field_templates.py and third_party/field_canopies. */','final class SilvaTemplates {','    private SilvaTemplates() {}','    static final byte[][] ROWS = {']
 for ident,data in items:lines+=['        // '+ident,'        Base64.getDecoder().decode("'+data+'"),']
 output.write_text('\n'.join(lines+['    };','}'])+'\n')
if __name__=='__main__':main()
