#!/usr/bin/env python3
"""Field sheet from actual MCA states; official client textures needed locally, never redistributed.
CLI: render.py NATIVE_QA_RUN official-client.jar OUT.jpg
"""
import sys,zipfile,io,math,collections
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
from validate import load
from plot import category,font
from botanic_plot import boxes
def unit(x):return x/np.linalg.norm(x)
class Render:
 def __init__(self,assets,dim):
  self.assets=zipfile.ZipFile(assets);self.textures={};self.W,self.H=dim
 def tex(self,block,top):
  k=(block,top);v=self.textures.get(k)
  if v is not None:return v
  base=block.split(':')[-1];leaf=base.endswith('_leaves');fence=base.endswith('_fence');b=base
  if fence:b=b[:-6]+'_planks'
  if b.endswith(('_log','_wood')):
   b=b.replace('_wood','_log')
   if top:b+='_top'
  im=Image.open(io.BytesIO(self.assets.read('assets/minecraft/textures/block/'+b+'.png'))).convert('RGBA')
  tex=np.array(im,dtype=float);tint={'spruce_leaves':(.44,.67,.53),'birch_leaves':(.62,.79,.43),'oak_leaves':(.52,.75,.34)}.get(base)
  if tint:tex[:,:,:3]*=tint
  self.textures[k]=tex.astype(np.uint8);return self.textures[k]
 def pic(self,blocks,frame_height,close,foot=False):
  W,H=self.W,self.H;h=frame_height
  eye=np.array((4.8,1.62,-8.2) if close else (h*.73,1.62,-h*1.47))
  aim=np.array((.4,max(4.4,h*.35),.35) if close else (.5,h*.45,.5))
  if foot:
   eye=np.array((4.3,1.62,-6.9));aim=np.array((.5,2.30,.3))
  front=unit(aim-eye);right=unit(np.cross(front,[0,1,0]));up=np.cross(right,front)
  f=(H/2)/math.tan(math.radians(49 if foot else 65 if close else 49)/2)
  sky=np.array([.56,.72,.84]);bottom=np.array([.85,.88,.81]);bg=sky+(bottom-sky)*np.linspace(0,1,H)[:,None]
  rgb=np.broadcast_to(bg[:,None,:],(H,W,3)).copy()*255
  # Neutral studio floor under the isolated specimen. Not a fabricated in-game landscape.
  yy,xx=np.mgrid[0:H,0:W];ray=front[None,None,:]+((xx-W/2)/f)[:,:,None]*right-((yy-H/2)/f)[:,:,None]*up
  with np.errstate(divide='ignore'): travel=-eye[1]/ray[:,:,1]
  good=(travel>0)&(travel<260)
  gx=eye[0]+travel*ray[:,:,0];gz=eye[2]+travel*ray[:,:,2]
  contact=np.exp(-((gx-.5)**2+(gz-.5)**2)/(5.2**2));fog=np.clip(travel/120.,0,1)
  ground=np.stack([135+32*fog-30*contact,153+25*fog-31*contact,112+39*fog-20*contact],axis=2)
  rgb[good]=ground[good];buf=np.full((H,W),np.inf)
  def tri(ss,uv,tex,shade):
   ax,ay=ss[0,:2];bx,by=ss[1,:2];cx,cy=ss[2,:2];xmin=max(0,math.floor(min(ax,bx,cx)));xmax=min(W-1,math.ceil(max(ax,bx,cx)));ymin=max(0,math.floor(min(ay,by,cy)));ymax=min(H-1,math.ceil(max(ay,by,cy)))
   if xmax<xmin or ymax<ymin:return
   den=(by-cy)*(ax-cx)+(cx-bx)*(ay-cy)
   if abs(den)<1e-8:return
   py,px=np.ogrid[ymin+.5:ymax+1.5,xmin+.5:xmax+1.5];u=((by-cy)*(px-cx)+(cx-bx)*(py-cy))/den;v=((cy-ay)*(px-cx)+(ax-cx)*(py-cy))/den;t=1-u-v
   keep=(u>=-1e-5)&(v>=-1e-5)&(t>=-1e-5)
   ds=ss[:,2];inv=(u/ds[0]+v/ds[1]+t/ds[2])
   depths=np.where(inv>1.e-7,1./np.maximum(inv,1.e-9),1.e9);sl=np.s_[ymin:ymax+1,xmin:xmax+1];keep &= depths<buf[sl]
   if not np.any(keep):return
   ux=(u*uv[0][0]/ds[0]+v*uv[1][0]/ds[1]+t*uv[2][0]/ds[2])*depths;uy=(u*uv[0][1]/ds[0]+v*uv[1][1]/ds[1]+t*uv[2][1]/ds[2])*depths
   sam=tex[np.clip((np.clip(uy,0,1)*(tex.shape[0]-.001)).astype('int32'),0,tex.shape[0]-1),np.clip((np.clip(ux,0,1)*(tex.shape[1]-.001)).astype('int32'),0,tex.shape[1]-1)]
   keep &= sam[:,:,3]>100
   rgb[sl][keep]=np.minimum(255,sam[:,:,:3][keep]*shade);buf[sl][keep]=depths[keep]
  # Six ordered unit-cube faces with Minecraft UV axes.
  faces=(((0,0,-1),((1,1,0),(0,1,0),(0,0,0),(1,0,0)),.98),((0,0,1),((0,1,1),(1,1,1),(1,0,1),(0,0,1)),.78),((-1,0,0),((0,1,0),(0,1,1),(0,0,1),(0,0,0)),1.02),((1,0,0),((1,1,1),(1,1,0),(1,0,0),(1,0,1)),.83),((0,1,0),((0,1,0),(1,1,0),(1,1,1),(0,1,1)),1.19),((0,-1,0),((0,0,1),(1,0,1),(1,0,0),(0,0,0)),.63))
  for pos,(b,prop) in blocks.items():
   p=np.array(pos);isf=category(b)=='fence'
   for x0,y0,z0,x1,y1,z1 in boxes(b,prop):
    lo=np.array([x0,y0,z0]);span=np.array([x1-x0,y1-y0,z1-z0])
    for n,vr,shade in faces:
     nb=tuple(p+n)
     if not isf and nb in blocks and category(blocks[nb][0])=='wood':continue
     vertices=p+lo+span*np.array(vr)
     if np.dot(eye-vertices[0],n)<=0:continue
     v=vertices-eye;z=v@front
     if np.min(z)<.08:continue
     ss=np.column_stack([W/2+(v@right)/z*f,H/2-(v@up)/z*f,z])
     tex=self.tex(b,n[1]!=0);ww=span[0] if n[0]==0 else span[2];hh=span[2] if n[1] else span[1]
     umin=(1-ww)/2;vmin=(1-hh)/2;uv=np.array([(umin,vmin),(umin+ww,vmin),(umin+ww,vmin+hh),(umin,vmin+hh)])
     tri(ss[[0,1,2]],uv[[0,1,2]],tex,shade);tri(ss[[0,2,3]],uv[[0,2,3]],tex,shade)
  return Image.fromarray(np.uint8(np.clip(rgb,0,255)))
def main():
 t=load(sys.argv[1]);assets=sys.argv[2];w,h=448,408;pic=Render(assets,(w,h));margin=20;gap=10;hh=92
 im=Image.new('RGB',(3*w+2*margin+2*gap,hh+3*h+2*gap+45),'#172820');dr=ImageDraw.Draw(im);dr.text((20,12),'Terra Alpina   /   Атлас деревьев',font=font(31,True),fill='#f0f3db');dr.text((20,56),'Сохранённые блоки Fabric 26.3 · одна высота глаз (1,62 блока), одинаковые условия для каждой пары',font=font(17),fill='#c0d0bb')
 for i,(id,title) in enumerate([('open_pine','Сосна'),('valley_birch','Берёза'),('valley_aspen','Осина')]):
  xx=margin+i*(w+gap);old=t[3,id+'_ecology'];new=t[0,id+'_field'];H=max(y for x,y,z in old.keys()|new.keys())+1
  for j,(tree,label,close) in enumerate([(old,title+' · Alpha18',False),(new,title+' · Alpha19',False),(new,'С тропы · Alpha19',True)]):
   yy=hh+j*(h+gap);im.paste(pic.pic(tree,H if not close else max(y for x,y,z in tree)+1,close),(xx,yy));dr.rounded_rectangle((xx+9,yy+9,xx+224,yy+39),6,fill='#1d3228');dr.text((xx+18,yy+15),label,font=font(16,True),fill='#f2f1e0')
 dr.text((20,im.height-29),'Реконструкция из нативного тестового мира с текстурами клиента Minecraft. Студийный фон и освещение, не скриншот игры.',font=font(15),fill='#bed0b9')
 im.save(sys.argv[3],quality=92,optimize=True)
if __name__=='__main__':main()
