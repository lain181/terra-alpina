"""Measure one complete connected wet footprint in an actual paired LakeWindow raster.
ARGS: old-dir new-dir n step x0 z0 anchor-x anchor-z final-water-Y"""
import sys,numpy as np
from scipy.ndimage import label,distance_transform_edt
from pathlib import Path
o,n=map(Path,sys.argv[1:3]);m,step,x0,z0,x,z,y=map(int,sys.argv[3:10]);row=512//step
dt=np.dtype([('h','>f4'),('w','>i2'),('marine','?'),('river','?')])
def read(d):
 a=np.empty((m*row,m*row),dt)
 for j in range(m):
  for i in range(m):a[j*row:(j+1)*row,i*row:(i+1)*row]=np.fromfile(d/f'{i}_{j}.bin',dt).reshape(row,row)
 return a
a,b=read(o),read(n);wet=lambda a:(a['w']>0)&(a['h']<a['w'])
v=(z-z0)//step,(x-x0)//step;comp,k=label(wet(b)&(b['w']==y),np.ones((3,3)));index=comp[v];assert index!=0
body=comp==index;assert not any((body[0,:].any(),body[-1,:].any(),body[:,0].any(),body[:,-1].any()))
print('wet area (sample estimate)',int(body.sum())*step*step,'sample count',int(body.sum()),'sea overlap',int(b['marine'][body].sum()),'river overlap',int(b['river'][body].sum()),'previous wet inside',int(wet(a)[body].sum()),'final water level',y)
assert not b['marine'][body].any() and not b['river'][body].any() and not wet(a)[body].any()
outer=(distance_transform_edt(~wet(b))*step)>250
if outer.any():print('median, p90 and maximum absolute height change over 250 blocks from ANY final water:',np.quantile(np.abs(b['h']-a['h'])[outer],[.5,.9,1]).tolist())
