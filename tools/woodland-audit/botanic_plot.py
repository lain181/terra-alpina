#!/usr/bin/env python3
"""Compare saved Alpha10/11 tree blocks; fence post/rail dimensions follow vanilla model bounds."""
import argparse, collections, json, math
from pathlib import Path
from PIL import Image,ImageDraw
from plot import World,read_tree,category,stats as oldstats,sub,dot,font,material,FACES,norm,cross

SPECIES=('Ель','Сосна','Берёза','Дуб')
DIR={(0,0,-1):'north',(1,0,0):'east',(0,0,1):'south',(-1,0,0):'west'}

def add(p,q): return tuple(a+b for a,b in zip(p,q))

def is_on(props,d): return props.get(d) in ('true',True,1)

def checked_stats(blocks):
    report=oldstats(blocks)
    wood={p for p,(b,_) in blocks.items() if category(b) in ('wood','fence')}
    fences={p:props for p,(b,props) in blocks.items() if category(b)=='fence'}
    def connected(p,q,d):
        if q not in wood:return False
        direction=DIR.get(d)
        if direction is None:return True
        if p in fences and not is_on(fences[p],direction):return False
        if q in fences and not is_on(fences[q],DIR[tuple(-v for v in d)]):return False
        return True
    queue=collections.deque([(0,0,0)]); seen={(0,0,0)} if (0,0,0) in wood else set()
    while queue:
        p=queue.popleft()
        for d,_,_ in FACES:
            q=add(p,d)
            if q not in seen and connected(p,q,d):seen.add(q);queue.append(q)
    report.update(fences=len(fences),all_woody_blocks=len(wood),connected_woody_blocks=len(seen),
                  horizontal_rails=sum(is_on(prop,d) for prop in fences.values() for d in DIR.values()),
                  trunk_base_logs=sum(p[1]==0 and p not in fences for p in wood),
                  floating_woody_blocks=len(wood-seen))
    return report


def boxes(block,props):
    if category(block)!='fence':return [(0,0,0,1,1,1)]
    # Vanilla block model: 4/16-wide center post, two slim rails each side.
    out=[(6/16,0,6/16,10/16,1,10/16)]
    for key in ('north','east','south','west'):
        if not is_on(props,key):continue
        for y in (6/16,12/16):
            ymax=y+3/16
            out.append({'north':(7/16,y,0,9/16,ymax,6/16),'south':(7/16,y,10/16,9/16,ymax,1),
                        'east':(10/16,y,7/16,1,ymax,9/16),'west':(0,y,7/16,6/16,ymax,9/16)}[key])
    return out

def color(block,p,mult):
    if category(block)!='fence':return material(block,p,mult)
    c=(180,143,96) if 'spruce' in block else (215,196,151) if 'birch' in block else (112,82,57) if 'dark_oak' in block else (171,126,77)
    jitter=((p[0]*13+p[1]*23+p[2]*17)%19-9)/130
    return tuple(round(max(0,min(255,x*(mult+jitter)))) for x in c)

def panel(blocks,h,w,height,close=False):
    c=(6,1.65,-8) if close else (17,1.65,-26); target=(.5,h*(.35 if close else .44),.5)
    f=norm(sub(target,c));right=norm(cross(f,(0,1,0)));up=cross(right,f)
    def proj(p):
        d=sub(p,c);depth=dot(d,f);return dot(d,right)/depth,dot(d,up)/depth,depth
    baseline=proj((.5,0,.5))[1];peak=proj((.5,h*(.70 if close else 1),.5))[1]
    scale=min((height-44)/(peak-baseline),w*1.35);mid=(peak+baseline)*.5
    def screen(p):
        x,y,d=proj(p);return (round(w*.5+scale*x),round(height*.51-scale*(y-mid))),d
    img=Image.new('RGB',(w,height));d=ImageDraw.Draw(img)
    for y in range(height):
        t=y/height;d.line((0,y,w,y),fill=tuple(round(a+(b-a)*t) for a,b in zip((148,185,211),(229,235,219))))
    _,gy=screen((c[0]+2048*(.5-c[0]),0,c[2]+2048*(.5-c[2])))[0]
    if gy<height:d.rectangle((0,gy,w,height),fill=(128,148,102))
    for x,z in {(x,z) for x,y,z in blocks}:
        try:q=[screen((x+xx,0,z+zz))[0] for xx,zz in ((0,0),(1,0),(1,1),(0,1))]
        except ZeroDivisionError:continue
        if max(abs(x) for x,y in q)<5*w and max(abs(y) for x,y in q)<5*height:d.polygon(q,fill=(107,126,90))
    faces=[]
    for p,(b,props) in blocks.items():
        fence=category(b)=='fence';x,y,z=p
        for x0,y0,z0,x1,y1,z1 in boxes(b,props):
            for dir,vertices,shade in FACES:
                neighbor=blocks.get(add(p,dir))
                if not fence and neighbor and category(neighbor[0])!='fence':continue
                center=(x+(x0+x1)/2+(x1-x0)*dir[0]/2,y+(y0+y1)/2+(y1-y0)*dir[1]/2,z+(z0+z1)/2+(z1-z0)*dir[2]/2)
                if dot(sub(c,center),dir)<=0:continue
                try:q=[screen((x+x0+(x1-x0)*dx,y+y0+(y1-y0)*dy,z+z0+(z1-z0)*dz)) for dx,dy,dz in vertices]
                except ZeroDivisionError:continue
                if any(depth <= .4 for _,depth in q):continue
                faces.append((sum(depth for _,depth in q),[pt for pt,_ in q],color(b,p,shade)))
    for _,q,col in sorted(faces,reverse=True):d.polygon(q,fill=col,outline=tuple(max(0,c-5) for c in col))
    return img

def render(trees,out,close):
    w,h=426,550;padding,margin,head=10,24,112
    im=Image.new('RGB',(2*margin+4*w+3*padding,head+2*h+3*padding+35),(24,38,33));d=ImageDraw.Draw(im)
    d.text((margin,19),'Terra Alpina  /  Новая ботаника — Alpha 11',font=font(31,True),fill=(238,242,219))
    d.text((margin,65),'Под кроной · камера в 1,65 м над землёй и 10 блоках от ствола' if close else 'Внешняя форма · обе версии с одинаковой камерой и масштабом',font=font(20),fill=(175,204,182))
    for i,name in enumerate(SPECIES):
        pair=[trees[(v,i)] for v in ('ecology','botanic')];maxh=max(oldstats(t)['height'] for t in pair)
        for j,t in enumerate(pair):
            x=margin+(w+padding)*i;y=head+(h+padding)*j
            im.paste(panel(t,maxh,w,h,close),(x,y));d.rounded_rectangle((x+12,y+11,x+225,y+44),radius=7,fill=(24,38,33));d.text((x+22,y+17),f'{name} · Alpha {10+j}',font=font(20,True),fill=(238,242,219))
    d.text((margin,im.height-29),'Из блоков сохранённого мира Fabric 26.3 · модели тонких заборов по их состояниям · не скриншот клиента',font=font(14),fill=(165,190,170));im.save(out,optimize=True)

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--region',type=Path,required=True);p.add_argument('--out',type=Path,required=True);a=p.parse_args();a.out.mkdir(exist_ok=True,parents=True)
    world=World(a.region);trees={(v,i):read_tree(world,16+i*32,65,16+j*32) for i in range(4) for j,v in enumerate(('ecology','botanic'))}
    report={f'{v}-{i}':checked_stats(t) for (v,i),t in trees.items()};edge=read_tree(world,160,65,16);report['edge']=checked_stats(edge)
    for v in ('botanic','edge'):
        for key,row in report.items():
            if not key.startswith(v):continue
            assert row['leaves']>0 and row['fences']>0,key
            assert row['supported_leaves']==row['leaves'] and row['distance_7']==0,(key,row)
            assert row['connected_woody_blocks']==row['all_woody_blocks'],(key,row)
    (a.out/'metrics.json').write_text(json.dumps(report,indent=2)+'\n');print(json.dumps(report,indent=2))
    render(trees,a.out/'alpina11-botanic-eye-level.png',False);render(trees,a.out/'alpina11-botanic-under-canopy.png',True)
if __name__=='__main__':main()
