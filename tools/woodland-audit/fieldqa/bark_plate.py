#!/usr/bin/env python3
"""Compare both generated stem types in the real save, with the approved spruce reference."""
import sys
from pathlib import Path
from PIL import Image,ImageDraw
from render import Render
from validate import load
from plot import font,category
def main():
 t=load(sys.argv[1]);w,h=352,302;p,g=16,8;top=82;cap=30
 im=Image.new('RGB',(4*w+2*p+3*g,top+3*(h+cap+g)+26),'#182720');d=ImageDraw.Draw(im);r=Render(sys.argv[2],(w,h))
 d.text((p,12),'Terra Alpina   /   Обычные стволы и тонкие стволы',font=font(29,True),fill='#f4f3e7')
 d.text((p,52),'Сверху: дерево целиком. Середина: его ствол с тропы. Снизу: тонкий вариант той же породы. Показаны четыре породы.',font=font(16),fill='#c1d2b9')
 for i,(k,title) in enumerate([('alpine_spruce_stand','Ель'),('open_pine_field','Сосна'),('valley_birch_field','Берёза'),('valley_aspen_field','Осина')]):
  pool=[(row,a) for (row,key),a in t.items() if key==k and row!=4]
  # Show real naturally drawn examples, not altered blocks on a studio tree. Match height where possible.
  with_b=[a for row,a in pool if category(a[0,0,0][0])=='wood'];slim=[a for row,a in pool if category(a[0,0,0][0])=='fence']
  H=lambda a:1+max(y for x,y,z in a)
  def score(pair):
   a,b=pair;visible=0
   for y in range(3):
    if all((dx,y,dz) not in a for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))):visible+=1
   return (3-visible,abs(H(a)-H(b)),-H(a))
  aa,bb=min(((a,b) for a in with_b for b in slim),key=score)
  if i==0 and category(t[8,k][0,0,0][0])=='fence':
   bb=t[8,k] # same baseline seed previously shown to the player: true, exact narrow-foot draw
  x=p+i*(w+g);name={1:'Цельное еловое бревно',2:'Цельное берёзовое бревно',3:'Цельное бревно тополя'}.get(i,'Цельное еловое бревно')
  for j,(tree,label,foot) in enumerate(((aa,title,False),(aa,name,True),(bb,title+' · тонкий ствол',True))):
   y=top+j*(h+cap+g);im.paste(r.pic(tree,26,foot,foot),(x,y));d.rectangle((x,y+h,x+w-1,y+h+cap-1),fill='#24392b');d.text((x+9,y+h+4),label,font=font(15,True),fill='#f0f3db')
 d.text((p,im.height-23),'Блоки и материалы сохранены самим Minecraft 26.3. Фон и свет студийные. Высота камеры 1,62 блока, не снимок клиента.',font=font(14),fill='#c3d1bd');im.save(sys.argv[3],quality=92,optimize=True)
if __name__=='__main__':main()
