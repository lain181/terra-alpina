"""Render measured before/after DEMs. Usage: python draw_lakes.py old-dir new-dir tile-count step seed x0 z0 output.jpg [title]."""
import sys
from pathlib import Path
import numpy as np
from scipy.ndimage import gaussian_filter
from PIL import Image,ImageDraw,ImageFont
old,new=map(Path,sys.argv[1:3]);n,step=int(sys.argv[3]),int(sys.argv[4]); seed,x0,z0=sys.argv[5:8];target=Path(sys.argv[8]);title=sys.argv[9] if len(sys.argv)>9 else 'Новые внутренние озёра'
row=512//step;size=n*row;dtype=np.dtype([('h','>f4'),('s','>i2'),('marine','?'),('river','?')])
def load(root):
 d=np.empty((size,size),dtype)
 for j in range(n):
  for i in range(n):
   tile=np.fromfile(root/f'{i}_{j}.bin',dtype);assert tile.size==row**2
   d[j*row:(j+1)*row,i*row:(i+1)*row]=tile.reshape(row,row)
 return d
A,B=load(old),load(new);rast=[]
for d in (A,B):
 h=d['h'].astype(float);s=d['s'].astype(float);wet=(s>0)&(h<s)
 heights=[-50,64,90,135,205,320,540];palette=np.array([[116,137,98],[123,151,103],[147,166,111],[164,166,123],[167,153,128],[176,170,151],[224,217,202]])
 base=np.stack([np.interp(h,heights,palette[:,k]) for k in range(3)],axis=2)
 dz,dx=np.gradient(gaussian_filter(h,.85),step,step);shade=(1.5-.65*dx-.68*dz)/np.sqrt(2.25+dx*dx+dz*dz);base*=np.clip(.72+.31*shade,.48,1.09)[:,:,None]
 contours=np.floor(h/25);edge=(contours!=np.roll(contours,1,axis=0))|(contours!=np.roll(contours,1,axis=1));edge[0,:]=False;edge[:,0]=False;base[edge]*=.90
 dep=np.clip(np.maximum(0,s-h)/50,0,1);water=np.stack([74-43*dep,158-63*dep,185-43*dep],axis=2);base[wet]=water[wet]
 rast.append((Image.fromarray(np.uint8(np.clip(base,0,255))),wet))
W,H=1436,904;im=Image.new('RGB',(W,H),'#f5f2e8');d=ImageDraw.Draw(im)
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf';bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def text(x,y,t,k=23,b=False):d.text((x,y),t,font=ImageFont.truetype(bold if b else font,k),fill='#24372c')
text(32,17,title,36,True);text(33,70,f'Сид {seed}   ·   X {x0}, Z {z0}   ·   {n*512} × {n*512} блоков   ·   Север сверху',23)
for k,(pic,wet) in enumerate(rast):
 x=32+704*k;im.paste(pic.resize((670,670),Image.Resampling.BILINEAR),(x,155));text(x,114,['До · Alpha20','После · Alpha21'][k],27,True)
 scale=500 if n<=6 else 1000;xx=x+20;yy=795;ln=int(scale/(n*512)*670);d.rectangle((xx-7,yy-21,xx+max(109,ln+8),yy+9),fill='#f5f2e8');d.line((xx,yy,xx+ln,yy),fill='#253b30',width=3);text(xx+2,yy-21,f'{scale} блоков',15)
text(32,851,'Синий: поверхность воды; оттенок показывает глубину. Рельеф и вода измерены в генераторе, а не нарисованы.',20)
im.save(target,quality=94,subsampling=0)
print('Window wet cells before/after, generated additional wet (grid step² per cell):',rast[0][1].sum(),rast[1][1].sum(),np.count_nonzero(rast[1][1]&~rast[0][1]),step**2)
