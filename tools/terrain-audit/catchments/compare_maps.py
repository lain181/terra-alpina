"""Make a seed-1 plate from TerrainTransect (body) + CatchmentAudit (climatic affiliation)."""
from pathlib import Path
import sys,numpy as np
from PIL import Image,ImageDraw,ImageFont
from scipy.ndimage import gaussian_filter
root=Path(sys.argv[1]);out=Path(sys.argv[2])
D=384;dt=np.dtype([('h','>f4'),('w','>i2'),('p','u1',4)])
c=np.fromfile(root/'climate-1.bin',np.uint8).reshape(449,449,10)[32:416,32:416].astype(float)/255
cols=np.array([[239,204,143],[155,149,183],[101,159,124],[148,112,98]])
W,H=1488,966;im=Image.new('RGB',(W,H),'#f5f2e9');dr=ImageDraw.Draw(im)
font='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf';bold='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def txt(p,s,h=24,color='#242f2b',b=False):dr.text(p,s,font=ImageFont.truetype(bold if b else font,h),fill=color)
txt((33,20),'Альпийская область у спавна',41,b=True);txt((36,76),'Terra Alpina  ·  сид 1  ·  6144 × 6144 блока  ·  одинаковые координаты и масштаб',24)
maps=[]
for k,g in enumerate([28,29]):
 d=np.empty((D,D),dt)
 for f in (root/f'actual{g}').glob('*.bin'):
  i,j=map(int,f.stem.split('_'));d[j*32:j*32+32,i*32:i*32+32]=np.fromfile(f,dt).reshape(32,32)
 h=d['h'].astype(float);wet=(d['w']>0)&(h<d['w'])
 p=c[:,:,k*5:k*5+4];clr=p@cols
 dz,dx=np.gradient(gaussian_filter(h,.6),16,16);shade=((-.58*dx-.78*dz)+1.3)/np.sqrt(dx*dx+dz*dz+1.69)
 base=clr*(.72+.33*np.clip(shade,-1,1))[:,:,None];base+=(np.clip(h-170,0,280)/25)[:,:,None]
 # Fine topographic lines every 40 blocks without altering coordinates or heights.
 levels=np.floor(h/40);line=(levels!=np.roll(levels,1,0))|(levels!=np.roll(levels,1,1));line[:,0]=0;line[0]=0
 base[line]*=.87
 # Preserve lakes and channels from the actual water stage (no artistic inferred rivers).
 dep=np.clip((d['w']-h)/40,0,1)
 water=np.stack([76-27*dep,161-47*dep,191-37*dep],axis=2)
 base[wet]=water[wet]
 maps.append((h,wet))
 sheet=Image.fromarray(np.uint8(np.clip(base,0,255))).resize((692,692),Image.Resampling.BILINEAR)
 left=36+k*724;top=163
 im.paste(sheet,(left,top));txt((left,120),['До  ·  Alpha19 / Gen28','После  ·  Alpha20 / Gen29'][k],29,b=True)
 x,y=left+346,top+346;dr.ellipse((x-4,y-4,x+4,y+4),fill='white',outline='#142018',width=2)
 # Scale bar 1000 blocks, in-map small Cartesian north marker (z increases south).
 x,y=left+20,top+651;dr.rectangle((x-5,y-20,x+123,y+9),fill='#f5f2e9');dr.line((x,y,x+113,y),fill='#26362e',width=3);dr.line((x,y-3,x,y+3),fill='#26362e',width=2);dr.line((x+113,y-3,x+113,y+3),fill='#26362e',width=2);txt((x+10,y-19),'1000 блоков',14)
txt((36,871),'Цвет: климатическая провинция. Тени и линии: реальная высота. Голубой: вода. Точка: (0, 0).',21)
labels=['Альпы','Шотландия','Бореальная равнина','Вулканическое нагорье']
xx=36
for rgb,label_,wid in zip(cols,labels,[168,238,345,358]):
 dr.rectangle((xx,921,xx+20,941),fill=tuple(rgb));txt((xx+30,914),label_,21);xx+=wid
im.save(out,quality=94,subsampling=0)
for h,w in maps:print('quantiles',np.quantile(h,[.5,.9,.99,1]),'home',h[192,192],'wet cells',w.sum(),'dry summits over Y300',np.count_nonzero(h>300))
