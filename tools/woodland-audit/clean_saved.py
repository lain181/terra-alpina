#!/usr/bin/env python3
"""Check independent saved MC blockstates and prepare a field sheet from a real native placement.
Usage: clean_saved.py NATIVE_RUN OUTPUT [--renderer LOCAL_TEXTURE_RENDERER_DIRECTORY]
The optional renderer takes no web inputs and requires the player's own official client resources.
"""
import argparse,collections,json,math,sys
from pathlib import Path
from PIL import Image, ImageDraw
from botanic_plot import checked_stats, panel, font
from plot import World, read_tree, category

def controls(p):
 s=p.get('persistent','false');return s in ('true',True,1)
def cells_from(w,r):
 return read_tree(w,*r['xyz'])
def report(t):
 d=checked_stats(t);wood=[p for p,(b,_) in t.items() if category(b) in ('wood','fence')];logs=[p for p,(b,_) in t.items() if category(b)=='wood']
 d.update(sideways_wood=sum(x!=0 or z!=0 for x,y,z in wood),horizontal_axis=sum(props.get('axis','y')!='y' for p,(b,props) in t.items() if category(b)=='wood'),persistent_leaves=sum(controls(props) for p,(b,props) in t.items() if category(b)=='leaves'),full_exposed_log_sides=sum(t.get((x+dx,y,z+dz),('',{}))[0]!='minecraft:spruce_leaves' for x,y,z in logs for dx,dz in ((-1,0),(1,0),(0,-1),(0,1))),leaf_only_tip=d['height']-1-max((p[1] for p in logs),default=-1),palette=dict(collections.Counter(b for b,p in t.values())))
 return d

def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('native',type=Path);p.add_argument('out',type=Path);p.add_argument('--renderer',type=Path);a=p.parse_args();a.out.mkdir(exist_ok=True,parents=True)
 saved_world=World(a.native/'server/spruce-plot/dimensions/minecraft/overworld/region')
 allrows=json.loads((a.native/'placements.json').read_text())['placements'];rows=[r for r in allrows if r['row']!=-1];trees={(r['row'],r['feature']):cells_from(saved_world,r) for r in rows}
 data={};clean=0
 for r in rows:
  key=r['feature'];t=trees[r['row'],key];d=report(t);data[f"row{r['row']}/{key}"]={**d,'xyz':r['xyz']};
  if key.endswith('_clean'):
   assert d['leaves']>20 and d['supported_leaves']==d['leaves'] and d['distance_7']==0,(key,d)
   assert d['sideways_wood']==d['horizontal_axis']==d['horizontal_rails']==d['floating_woody_blocks']==d['persistent_leaves']==0,(key,d)
   assert set(d['palette'])=={'minecraft:spruce_leaves','minecraft:spruce_fence','minecraft:spruce_log'},(key,d)
   assert 1<=d['fences']<=2 and d['leaf_only_tip']>=2 and d['full_exposed_log_sides']==0,(key,d)
   clean+=1
 assert clean==14
 (a.out/'native-block-audit.json').write_text(json.dumps(data,indent=2)+'\n')
 leaf_total=sum(d['leaves'] for k,d in data.items() if k.endswith('_clean'))
 print(f'PASS: {len(rows)} saved trees / {clean} new spruces / {leaf_total} individual natural leaves, none distance 7, zero side logs, zero exposed wood sides, no fence rails or floating components.',flush=True)
 names=[('young_spruce','Молодая ель'),('alpine_spruce','Альпийская ель'),('dense_spruce','Лесная ель'),('tower_spruce','Высокая ель')]
 width,height,margin,gap,head=360,450,24,8,88
 im=Image.new('RGB',(2*margin+4*width+3*gap,head+2*height+gap+42),(25,39,34));d=ImageDraw.Draw(im)
 d.text((margin,12),'Terra Alpina   /   Ели у тропы',font=font(30,True),fill='#f5f3df');d.text((margin,53),'Настоящие блоки сохранённого мира, без схематично нарисованных крон. Верх: целиком. Низ: с близкого расстояния.',font=font(16),fill='#b8d1b7')
 for i,(key,ru) in enumerate(names):
  t=trees[16,key+'_clean'];h=data['row16/'+key+'_clean']['height'];x=margin+i*(width+gap)
  for j in range(2):
   y=head+j*(height+gap);im.paste(panel(t,h,width,height,bool(j)),(x,y))
   if j==0:
    d.rounded_rectangle((x+8,y+8,x+211,y+39),6,fill='#1c2d25');d.text((x+17,y+13),ru,font=font(17,True),fill='#f5f3df')
 d.text((margin,im.height-28),'Воксельная реконструкция тестовых чанков Fabric 26.3 · не скриншот клиента · без боковых брёвен',font=font(15),fill='#b8d1b7')
 im.save(a.out/'Conifers-forms.jpg',quality=94)
 if not a.renderer:return
 sys.path.insert(0,str(a.renderer.resolve()));from texture_preview import render
 # Ground was physically placed in the test world at y=64; reconstruct its top at relative y=-1.
 # World axes, dimensions, positions, block states and all tree textures come from saved blocks.
 pix=[]
 for key,ru,which in [('dense_spruce','Лесная ель',48),('young_spruce','Молодая ель',48),('tower_spruce','Высокая ель',48)]:
  t=trees[which,key+'_clean'];h=report(t)['height'];fieldset={(x,y,z):(b.split(':')[-1],pr) for (x,y,z),(b,pr) in t.items()}
  # Each local scene is inside row z=48 of the native grass court. Reconstruct
  # enough of that actual court to include the player and the foreground.
  for x in range(-46,47):
   for z in range(-46,51):fieldset[x,-1,z]=('grass_block',{'snowy':'false'})
  for lab,eye,aim,fov,dims in [('whole',(h*.54,1.62,-h*.97),(.5,h*.43,.5),53,(560,620)),('walk',(4.4,1.62,-7.0),(.5,4.2,.5),74,(560,430))]:
   pic,n=render(fieldset,eye,aim,W=dims[0],H=dims[1],fov=fov)
   fn=a.out/f'{key}-{lab}.jpg';pic.save(fn,quality=94)
   if lab=='whole':pix.append((ru,h,pic))
   else:pix[-1]+=(pic,)
   print('render',key,lab,n,flush=True)
 w=560;h=1163;pad=16;out=Image.new('RGB',(3*w+pad*4,h),(23,37,31));d=ImageDraw.Draw(out);d.text((pad,6),'Ельники Terra Alpina  /  форма и вид с тропы',font=font(30,True),fill='#ecefdc');d.text((pad,45),'Один и тот же экземпляр сверху и снизу. Высота глаз 1,62 блока. Внизу до ствола около 8 блоков.',font=font(16),fill='#bccebc')
 for i,(ru,reach,whole,detail) in enumerate(pix):
  x=pad+(w+pad)*i;out.paste(whole,(x,74));out.paste(detail,(x,704));d.rounded_rectangle((x+8,83,x+243,114),6,fill='#1c2d25');d.text((x+17,88),f'{ru} · {reach} бл.',font=font(17,True),fill='#f5f3df')
 d.text((pad,h-22),'Рендер реальных сохранённых блоков и текстур Minecraft 26.3. Это не снимок экрана клиента.',font=font(14),fill='#bccebc');out.save(a.out/'Conifers-eye-level.jpg',quality=94)
 if any(r['row']==-1 for r in allrows):
  # Actual eight neighbouring trees; no copy/paste, scaling, relighting or randomized arrangement by the renderer.
  cluster={}
  for xx in range(76,140):
   for zz in range(155,216):
    for yy in range(65,115):
     c=saved_world.block(xx, yy, zz)
     if c:cluster[xx,yy-65,zz]=(c[0].split(':')[-1],c[1])
  for xx in range(51,157):
   for zz in range(128,223):cluster[xx,-1,zz]=('grass_block',{'snowy':'false'})
  pic,n=render(cluster,(104.5,1.62,132.5),(104.,13.0,182.),W=1300,H=785,fov=75)
  sheet=Image.new('RGB',(1300,867),(23,37,31));ds=ImageDraw.Draw(sheet);sheet.paste(pic,(0,52));ds.text((18,11),'Ельник с тропы  /  восемь соседних деревьев',font=font(25,True),fill='#f2f2e0');ds.text((18,843),'Тестовая посадка в сохранённом мире, не естественный биом. Глаза: 1,62 блока. Визуализация с текстурами Minecraft 26.3.',font=font(14),fill='#bfd0bd');sheet.save(a.out/'Conifers-grove.jpg',quality=95)
  print('native grove',len(cluster),n,flush=True)
if __name__=='__main__':main()
