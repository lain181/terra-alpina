import os,sys,json
from pathlib import Path
import numpy as np,pandas as pd
from scipy.ndimage import map_coordinates, gaussian_filter
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource
BASE=Path(__file__).parent
D=np.linspace(0,2*np.pi,24,endpoint=False);R=np.arange(16,513,16,dtype=float)
def maxrun(flags):
 n=flags.shape[1];out=np.zeros(flags.shape[0],int);cur=out.copy()
 for i in range(2*n):cur=(cur+1)*flags[:,i%n];out=np.maximum(out,cur)
 return np.minimum(out,n)
def metrics(top,h,water,grade,slope,iy,ix,step):
 y=top[iy,ix];g=grade[iy,ix];s=slope[iy,ix]
 dry=water[iy,ix]<=h[iy,ix]
 access=dry&(g<=.65)&(s<=.95)
 cnt=np.zeros_like(y)
 for dz,dx in [(-2,0),(2,0),(0,-2),(0,2)]:
  yy=iy+dz;xx=ix+dx
  cnt+=((np.abs(top[yy,xx]-y)<=20)&(water[yy,xx]<=h[yy,xx])&(grade[yy,xx]<.85))
 access &=cnt>=2
 eye=y+1.65
 rcoord=iy[:,None,None]+np.sin(D)[None,:,None]*R[None,None,:]/step
 ccoord=ix[:,None,None]+np.cos(D)[None,:,None]*R[None,None,:]/step
 coords=np.array([rcoord,ccoord])
 ry=map_coordinates(np.maximum(top,water),coords,order=1,mode='nearest')
 rwater=map_coordinates((water>h).astype(float),coords,order=0,mode='nearest')>.5
 a=(ry-eye[:,None,None])/R[None,None,:]
 prior=np.maximum.accumulate(a,axis=2)
 actual=np.ones(a.shape,dtype=bool);actual[:,:,1:]=a[:,:,1:]>=prior[:,:,:-1]-.0015
 visfar=actual&(R[None,None,:]>=144)
 enough=(visfar.sum(2)>=5)&(visfar&(R[None,None,:]>=320)).any(2)
 high=np.where(visfar,ry,-np.inf).max(2);low=np.where(visfar,ry,np.inf).min(2)
 dramatic=((high-low)>=35)|(visfar&rwater).any(2)
 deep=enough&dramatic;count=deep.sum(1);run=maxrun(deep)
 vista=(run>=4)|(count>=6)
 return dict(dry=dry,access=access,view=access&vista,depth=deep,run=run,count=count,y=y,g=g,s=s,visibleFraction=visfar.sum((1,2))/(24*(R>=144).sum()))

def run(name):
 d=pd.read_csv(BASE/f'{name}.csv');N=int(np.sqrt(len(d)))
 if len(d)!=145*145:print('incomplete',name,len(d));return
 xs=np.sort(d.x.unique());zs=np.sort(d.z.unique());step=xs[1]-xs[0]
 def arr(c):return d[c].to_numpy().reshape(N,N)
 iy,ix=np.meshgrid(np.arange(32,N-32,2),np.arange(32,N-32,2),indexing='ij')
 iy=iy.ravel();ix=ix.ravel()
 h0,h1=arr('h'),arr('h23');w0,w1=arr('water'),arr('water23')
 a=metrics(arr('top').astype(float),h0,w0,arr('grade'),arr('slope'),iy,ix,step)
 b=metrics(arr('top23').astype(float),h1,w1,arr('grade23'),arr('slope23'),iy,ix,step)
 gained=~a['view']&b['view'];lost=a['view']&~b['view']
 new_access=~a['access']&b['access'];lost_access=a['access']&~b['access']
 def sl(st):return int(st.sum())
 o=dict(name=name,n_sampled=len(iy),dry=sl(a['dry']),walkable_before=sl(a['access']),walkable_after=sl(b['access']),
        depth_before=sl(a['view']),depth_after=sl(b['view']),gained=sl(gained),lost=sl(lost),new_access=sl(new_access),lost_access=sl(lost_access),
        water_mismatch=sl(w0!=w1),wet_state_mismatch=sl((w0>h0)!=(w1>h1)),wet_bed_mismatch=sl((w0>h0)&(h0!=h1)),
        height_span_before=float(np.percentile(h0,95)-np.percentile(h0,5)),height_span_after=float(np.percentile(h1,95)-np.percentile(h1,5)),
        max_before=float(h0.max()),max_after=float(h1.max()),min_before=float(h0.min()),min_after=float(h1.min()),
        max_abs_delta=float(np.abs(h1-h0).max()),changed=sl(np.abs(h0-h1)>.001))
 # axis adjacent slopes all actual sampled grid. No new >2 edge if old <1.85.
 def edge(h):return np.r_[np.abs(np.diff(h,axis=0)).ravel(),np.abs(np.diff(h,axis=1)).ravel()]/step
 q0,q1=edge(h0),edge(h1)
 o['edge_over2_before']=sl(q0>2);o['edge_over2_after']=sl(q1>2);o['new_extreme_edges']=sl((q1>2)&(q0<1.85))
 o['gain_pct']=100*(o['depth_after']/max(1,o['depth_before'])-1)
 print(json.dumps(o),flush=True)
 points=[]
 rank=b['run']*3+b['count']+3*new_access-2*b['g']
 for k in np.argsort(-rank):
  if not gained[k]:continue
  x,z=int(xs[ix[k]]),int(zs[iy[k]])
  if any(np.hypot(x-p['x'],z-p['z'])<64 for p in points):continue
  dirs=b['depth'][k];best=int(np.argmax([dirs[np.arange(i,i+6)%24].sum() for i in range(24)]))
  yaw=int((np.degrees(D[best])+45-90+180)%360-180)
  points.append(dict(x=x,z=z,y=int(b['y'][k]+2),yaw=yaw,grade_before=round(float(a['g'][k]),3),grade_after=round(float(b['g'][k]),3),depth_arc_after=int(b['run'][k]*15),
      depth_sectors_before=int(a['count'][k]),depth_sectors_after=int(b['count'][k]),new_access=bool(new_access[k])))
  if len(points)>=10:break
 o['new_viewpoints']=points
 (BASE/f'{name}-stats.json').write_text(json.dumps(o,indent=2))
 pd.DataFrame(dict(x=xs[ix],z=zs[iy],grade22=a['g'],grade23=b['g'],walk22=a['access'],walk23=b['access'],view22=a['view'],view23=b['view'],gained=gained,lost=lost)).to_csv(BASE/f'{name}-viewpoints.csv',index=False)
 fig,axs=plt.subplots(1,3,figsize=(17,6),layout='constrained')
 ls=LightSource(azdeg=315,altdeg=35)
 for ax,h,title,m in [(axs[0],h0,'Gen22 inherited',a),(axs[1],h1,'Gen23 alpine relief transfer',b)]:
  rgb=ls.shade(h,cmap=plt.cm.terrain,vert_exag=1,dx=step,dy=step,blend_mode='overlay',vmin=60,vmax=620)
  ax.imshow(rgb,extent=[xs[0],xs[-1],zs[-1],zs[0]])
  ax.scatter(xs[ix[m['access']&~m['view']]],zs[iy[m['access']&~m['view']]],s=4,c='white',alpha=.6)
  ax.scatter(xs[ix[m['view']]],zs[iy[m['view']]],s=8,c='#35d882',alpha=.9)
  ax.set_title(title+f" · {int(m['view'].sum())} depth vistas")
 im=axs[2].imshow(h1-h0,extent=[xs[0],xs[-1],zs[-1],zs[0]],vmin=-105,vmax=105,cmap='coolwarm')
 axs[2].scatter(xs[ix[gained]],zs[iy[gained]],s=22,c='#00a85a',label='New depth vista',marker='+')
 axs[2].scatter(xs[ix[lost]],zs[iy[lost]],s=20,c='#db3c2c',label='Lost depth vista',marker='x')
 axs[2].legend(loc='lower center');axs[2].set_title('Actual Y delta and changed vistas')
 fig.colorbar(im,ax=axs[2],label='Height delta blocks')
 for ax in axs:ax.set_xlim(xs[32],xs[-33]);ax.set_ylim(zs[-33],zs[32]);ax.set_xlabel('Minecraft X');ax.set_ylabel('Minecraft Z')
 fig.suptitle(f'{name}: 1.65m ground eye, 24 beams to 512m. No vegetation assumed.',fontsize=14)
 fig.savefig(BASE/f'{name}-AB.png',dpi=150)
 plt.close(fig)
 return o
if __name__=='__main__':
 for n in sys.argv[1:]:run(n)
