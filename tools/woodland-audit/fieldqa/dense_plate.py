#!/usr/bin/env python3
"""Paint accepted spruce, revised tree, player eye and rejected silhouette at literal common cameras."""
from PIL import Image,ImageDraw
from render import Render
from validate import load
from plot import font,category
from pathlib import Path
import math,sys,collections
def main():
 new,old=load(sys.argv[1]),load(sys.argv[2]); r=Render(sys.argv[3],(404,404)); w=h=404;gap=10;pad=18;head=95
 cols=[(5,'alpine_spruce_clean','Ель · контроль'),(0,'open_pine_field','Сосна'),(0,'valley_birch_field','Берёза'),(0,'valley_aspen_field','Осина')]
 im=Image.new('RGB',(4*w+2*pad+3*gap,head+3*h+2*gap+45),'#182720');d=ImageDraw.Draw(im)
 d.text((pad,10),'Terra Alpina   /   Крона от нижних лап до верхушки',font=font(31,True),fill='#f1f3df')
 d.text((pad,54),'Сверху: новая форма. Ниже: вид с тропы. Внизу: отклонённая версия. Ель слева не менялась. Все камеры на 1,62 блока.',font=font(17),fill='#c1d2b9')
 for i,(row,k,title) in enumerate(cols):
  x=pad+i*(w+gap);a,b=new[row,k],old[row,k]
  leaves=lambda cells:sum(category(block)=='leaves' for block,pr in cells.values())
  yleaf=lambda cells:min(y for (xx,y,z),(block,pr) in cells.items() if category(block)=='leaves')
  for j,(tree,label,close) in enumerate(((a,title+' · сейчас',False),(a,'Та же крона с земли',True),(b,'Та же ель' if i==0 else title+' · было',False))):
   y=head+(h+gap)*j;pic=r.pic(tree,28 if not close else 17,close);im.paste(pic,(x,y));d.rounded_rectangle((x+8,y+9,x+266,y+40),5,fill='#1d3228');d.text((x+17,y+14),label,font=font(17,True),fill='#fff5e3')
   if j in (0,2):
    d.rounded_rectangle((x+8,y+h-35,x+290,y+h-9),5,fill='#21392b');d.text((x+16,y+h-32),f'{leaves(tree)} бл. листвы · нижний слой +{yleaf(tree)}',font=font(14),fill='#dce6c8')
 d.text((pad,im.height-29),'Реальные блоки сохранённых чанков, одни семена размещения, исходные текстуры Minecraft 26.3. Фон и свет студийные; не снимок клиента.',font=font(15),fill='#bfd0b9')
 im.save(sys.argv[4],quality=92,optimize=True)
if __name__=='__main__':main()
