from inspect18 import *
from matplotlib.colors import LinearSegmentedColormap as CM
from matplotlib import patheffects as pe
from matplotlib.ticker import MultipleLocator
def rgb(palette,values):
 return CM.from_list('p',palette,512)(np.clip(values,0,1))[...,:3]
ink='#173f42';teal='#147376'
fig=plt.figure(figsize=(12,12.9),dpi=170,facecolor='#f6f6ef')
def txt(x,y,t,s=12,c=ink,b='normal'):fig.text(x,y,t,color=c,fontsize=s,weight=b)
txt(.049,.96,'TERRA ALPINA    /    ALPHA 18                                        FABRIC 26.3     •     STANDARD',12,teal,'bold')
txt(.047,.909,'Речные дельты и каскады',30,ink,'bold')
for d,left,bot,width,cx,cz,side,title in [('da',.05,.461,.433,-1760,-7312,1216,'Сид 12345'),('db',.518,.461,.433,-17000,7350,1216,'Сид 654'),('ca',.05,.064,.344,-1700,-3250,1632,'Сид 12345   /   Основное русло')]:
 x,z,n,m,k=areas[d]; h,w,wet,s,r=load(d)
 flat=nd.gaussian_filter(np.where(wet,w,h),1.8)
 dz,dx=np.gradient(flat,k);shade=np.clip((dz+dx)*.56,-.39,.33)
 land=rgb(['#6a9960','#95b275','#bdc58a','#d9c698','#aa967f','#ece4d4'],(h-65)/(184 if d=='ca' else 85))
 im=np.clip(land*(1+shade[:,:,None]),0,1)
 depth=np.maximum(0,w-h)
 im[wet]=rgb(['#75d5ce','#249faa','#0a708d','#12456c','#113758'],(depth[wet]/40)**.65)
 ax=fig.add_axes([left,bot,width,width*12/12.9])
 ax.imshow(im,extent=(x-1,x+n*512-1,z+m*512-1,z-1))
 ax.set_xlim(cx-side/2,cx+side/2);ax.set_ylim(cz+side/2,cz-side/2)
 ax.set_xticks([]);ax.set_yticks([])
 for sp in ax.spines.values():sp.set_visible(False)
 txt(left,bot+width*12/12.9+.012,title,14,ink,'bold')
 ax.plot([cx-side*.45,cx-side*.45+256],[cz+side*.44]*2,color=ink,lw=5)
 ax.plot([cx-side*.45,cx-side*.45+128],[cz+side*.44]*2,color='white',lw=3)
 ax.text(cx-side*.45,cz+side*.414,'256 блоков',color='white',fontsize=9,path_effects=[pe.withStroke(linewidth=2,foreground=ink)])
 if d!='ca':txt(left,bot-.023,f'Центр карты     X {cx}     Z {cz}',11)
 else:
  for j,(a,b) in enumerate([(-2050,-2752),(-2048,-2912),(-2025,-3056),(-1994,-3200),(-1800,-3370),(-1658,-3540),(-1500,-3720)]):
   ax.scatter(a,b,s=104,c='#ffce72',edgecolor=ink,zorder=5)
   ax.text(a,b,str(j+1),fontsize=7,ha='center',va='center',weight='bold',color=ink,zorder=6)
txt(.44,.35,'Семь уступов по 3 блока',19,ink,'bold')
txt(.44,.318,'Уровень воды от истока к морю',12)
ax=fig.add_axes([.475,.16,.465,.126],facecolor='none')
ax.step(range(9),[85,82,79,76,73,70,67,64,64],where='post',color=teal,lw=2.6)
ax.fill_between(range(9),[85,82,79,76,73,70,67,64,64],61,step='post',color='#cde9e6')
ax.set_xticks(range(1,8));ax.set_yticks([64,70,76,82,85]);ax.set_ylim(62,87);ax.set_xlim(0,8)
ax.tick_params(length=0,pad=5,labelsize=9,colors=ink);ax.grid(axis='y',color=ink,alpha=.1)
for sp in ax.spines.values():sp.set_visible(False)
txt(.44,.101,'Цифры на карте отмечают уступы по ходу реки.',11)
txt(.44,.074,'Первый уступ     X −2050     Z −2752',11,teal,'bold')
txt(.05,.024,'Карты построены по высотам генератора с шагом 2 блока. Север сверху. Каждый уступ проверен с шагом 1 блок.',10,'#4e6b69')
fig.savefig('Alpina-18-Rivers.png')
