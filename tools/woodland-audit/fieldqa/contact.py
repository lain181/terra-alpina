#!/usr/bin/env python3
"""All 12 routes, an actual placed specimen of each in the native save; fixed camera, not concept art."""
import sys
from pathlib import Path
from PIL import Image,ImageDraw
from render import Render
from validate import load
from plot import font
def main():
 t=load(sys.argv[1]);w,h=336,286;g=10;p=16;top=84;caption=43
 colors=('#182822','#ecf2e3','#ccd7c9','#23392e')
 im=Image.new('RGB',(4*w+2*p+3*g,top+3*(h+caption+g)+28),colors[0]);d=ImageDraw.Draw(im);r=Render(sys.argv[2],(w,h))
 d.text((p,12),'Terra Alpina  /  Атлас двенадцати новых форм',font=font(29,True),fill=colors[1]);d.text((p,53),'У всех деревьев одна шкала и одна камера. Съёмка реконструкции с высоты глаз игрока.',font=font(16),fill=colors[2])
 ls=[('ridge_pine','Хребтовая сосна'),('open_pine','Луговая сосна'),('crowned_pine','Кронистая сосна'),('village_pine','Деревенская сосна'),('valley_birch','Долинная берёза'),('bent_birch','Изогнутая берёза'),('valley_aspen','Осина'),('golden_poplar','Золотистый тополь'),('autumn_larch','Осенняя лиственница'),('golden_larch','Золотая лиственница'),('meadow_oak','Луговой дуб'),('autumn_maple','Осенний клён')]
 for i,(k,title) in enumerate(ls):
  a=t[0,k+'_field'];x=p+(i%4)*(w+g);y=top+(i//4)*(h+caption+g)
  im.paste(r.pic(a,26,False),(x,y));d.rectangle((x,y+h,x+w-1,y+h+caption-1),fill=colors[3])
  d.text((x+10,y+h+9),title,font=font(18,True),fill=colors[1]);d.text((x+w-56,y+h+11),str(max(q[1] for q in a)+1)+' бл.',font=font(14),fill=colors[2])
 d.text((p,im.height-23),'Блоки из сохранённых чанков Fabric 26.3. Фон и свет студийные. Не снимок клиента.',font=font(14),fill=colors[2]);im.save(sys.argv[3],quality=92,optimize=True)
if __name__=='__main__':main()
