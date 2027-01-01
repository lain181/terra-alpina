"""Actual sampled heightfield perspective, simple illustrative terrain colors;
NOT a Minecraft client screenshot or generated reference art."""
import numpy as np,pandas as pd
from scipy.ndimage import map_coordinates
from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
import math
P=Path(__file__).parent
d=pd.read_csv(P/'home-v2.csv')
N=int(np.sqrt(len(d)));xs=np.sort(d.x.unique());zs=np.sort(d.z.unique());step=xs[1]-xs[0]
arr=lambda c:d[c].to_numpy().reshape(N,N)
# Ground eye at a previously verified gentle dry valley point, toward the
# actual mountain massif. Both panels have the same camera X/Z and yaw/pitch.
cx,cz=-688,-400
targetx,targetz=-688+342,-400+940
az=math.atan2(targetz-cz,targetx-cx);pitch=math.radians(15)
W,H=1200,650;hfov=math.radians(100)
f=np.array([math.cos(pitch)*math.cos(az),math.sin(pitch),math.cos(pitch)*math.sin(az)])
right=np.array([-math.sin(az),0,math.cos(az)])
up=np.cross(right,f)
axisX=np.linspace(-math.tan(hfov/2),math.tan(hfov/2),W)
axisY=np.linspace(math.tan(hfov/2)*H/W,-math.tan(hfov/2)*H/W,H)
u,v=np.meshgrid(axisX,axisY)
dirs=f[None,None,:]+u[:,:,None]*right[None,None,:]+v[:,:,None]*up[None,None,:]
dirs=dirs/np.linalg.norm(dirs,axis=2,keepdims=True)
dx,dy,dz=[dirs[:,:,i].ravel() for i in range(3)]
def sample(field,x,z,order=1):
 return map_coordinates(field,[(z-zs[0])/step,(x-xs[0])/step],order=order,mode='nearest')
def render(height,water):
 # Sample physical terrain/water surface from actual grid. No geometry painted
 # by hand. Keep the same colored material proxy in both versions.
 ground=float(sample(height,np.array([cx]),np.array([cz]))[0]);eye=ground+2.0
 surface=np.maximum(height,water)
 gy,gx=np.gradient(height,step);sl=np.hypot(gx,gy)
 n=W*H
 # Blue sky simple atmospheric gradient, independent of terrain.
 skybase=np.array([120,184,234.])
 elev=np.clip(dy,0,1)
 sky=skybase[None,:]*(1-.22*elev[:,None])+np.array([230,244,251.])[None,:]*(.22*elev[:,None])
 pix=sky.copy();hit=np.zeros(n,bool);active=np.ones(n,bool)
 t0=0.;last=np.full(n,eye)
 # Ground-scale near step then larger samples far; bilinear height interpolation.
 for t in np.r_[np.arange(1,64,2),np.arange(64,256,5),np.arange(256,2100,10)]:
  ids=np.flatnonzero(active)
  if not len(ids):break
  x=cx+dx[ids]*t;z=cz+dz[ids]*t;y=eye+dy[ids]*t
  inside=(x>=xs[0])&(x<=xs[-1])&(z>=zs[0])&(z<=zs[-1])
  active[ids[~inside]]=False
  ii=ids[inside]
  if not len(ii):continue
  x=x[inside];z=z[inside];y=y[inside]
  s=sample(surface,x,z);coll=y<=s
  if coll.any():
   jj=ii[coll]
   # Interpolate radial crossing based on successive signed clearance.
   cur=y[coll]-s[coll];prev=last[jj]
   frac=np.clip(prev/(prev-cur+1e-9),0,1)
   ti=t0+(t-t0)*frac
   xx=cx+dx[jj]*ti;zz=cz+dz[jj]*ti
   hh=sample(height,xx,zz);ww=sample(water,xx,zz,0);ss=sample(sl,xx,zz)
   nx=-sample(gx,xx,zz);nz=-sample(gy,xx,zz);ny=np.ones_like(nx)
   norm=np.sqrt(nx*nx+nz*nz+1)
   sun=np.clip((-0.42*nx+.80*ny-.43*nz)/norm,0,1)
   shade=.56+.44*sun
   # Two materials mixed by grade and altitude; rough high relief exposed.
   meadow=np.array([102,155,48.]);mountain=np.array([61,107,45.]);rock=np.array([125,122,113.]);snow=np.array([229,233,237.])
   v=np.clip((hh-110)/180,0,1)
   c=(1-v[:,None])*meadow+v[:,None]*mountain
   rocky=np.clip((ss-.44)/.64,0,1)*np.clip((hh-108)/70,0,1)
   c=(1-rocky[:,None])*c+rocky[:,None]*rock
   sn=np.clip((hh-312)/65,0,1)
   c=(1-sn[:,None])*c+sn[:,None]*snow
   c*=shade[:,None]
   # Tiny continuous surface color variation from actual coordinates, visual
   # proxy only. Same material formula in both panels.
   irr=.96+.04*np.sin(xx*.13)*np.cos(zz*.11)
   c*=irr[:,None]
   waterhit=ww>hh
   c[waterhit]=np.array([61,157,191.])
   haze=np.clip(1-np.exp(-ti/1500),0,.72)
   pix[jj]=c*(1-haze[:,None])+np.array([170,210,234.])*haze[:,None]
   hit[jj]=True;active[jj]=False
  last[ii[~coll]]=y[~coll]-s[~coll]
  t0=t
 return Image.fromarray(np.uint8(np.clip(pix.reshape(H,W,3),0,255))),ground
old,old_y=render(arr('h'),arr('water'))
new,new_y=render(arr('h23'),arr('water23'))
out=Image.new('RGB',(W*2,H+100),'#19212b')
out.paste(old,(0,65));out.paste(new,(W,65));dr=ImageDraw.Draw(out)
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
try:large=ImageFont.truetype(font,24);small=ImageFont.truetype(font,15)
except:large=small=None
dr.text((20,12),f'Gen22 inherited · eye above Y={old_y:.1f}',font=large,fill='white')
dr.text((W+20,12),f'Gen23 profile pilot · eye above Y={new_y:.1f}',font=large,fill='white')
dr.text((20,42),'Seed1, actual sampled terrain · same X/Z, view direction, palette',font=small,fill='#d3e2ef')
dr.text((W+20,42),'Illustrative material colors, not Minecraft block rendering',font=small,fill='#d3e2ef')
dr.text((20,H+72),'Ground perspective from actual RegionMap height grid (16-block samples; no authored landscape or screenshot).',font=small,fill='#eaeaea')
out.save(P/'home-v2-shore-perspective.png')
