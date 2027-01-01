import numpy as np,scipy.ndimage as nd, matplotlib.pyplot as plt,sys
areas={'da':(-2560,-8192,3,4,2),'db':(-17920,6656,3,3,2),'ca':(-2560,-4096,3,4,2),'la':(-9216,-8192,16,16,8),'lb':(-18432,9216,16,16,8)}
def load(d):
 x,z,n,m,k=areas[d]
 typ=np.dtype([('h','>f4'),('w','>i2'),('sea','u1'),('river','u1')])
 a=np.block([[np.fromfile(f'{d}/{u}_{v}',typ).reshape(512//k,-1) for u in range(n)] for v in range(m)])
 h,w,s,r=[a[i].astype(float) for i in a.dtype.names]; wet=(w>0)&(w>h)
 return h,w,wet,s,r
def stats(d):
 x,z,n,m,k=areas[d];h,w,wet,s,r=load(d)
 lab,c=nd.label(~wet);border=np.unique(np.r_[lab[0],lab[-1],lab[:,0],lab[:,-1]])
 print(d,'islands',sorted([v*k*k for i,v in enumerate(np.bincount(lab.ravel())) if i and i not in border and v*k*k>350],reverse=True)[:15])
 t,c=nd.label(wet); print('levels',np.unique(w[wet]),'largest wet',sorted(np.bincount(t.ravel())[1:])[-4:],'micro',np.sum(r==2))
 for axis in [0,1]:
  g=np.abs(w-np.roll(w,1,axis));g[~(wet&np.roll(wet,1,axis))]=0;g[0]=0;g[:,0]=0; print('drop',g.max(),(g>=2).sum())
  for i,j in np.argwhere(g>=2)[::50][:4]: print(x+j*k,z+i*k,w[i,j],g[i,j])
 return np.where(wet,-10-(w-h)*.75 if d!='ca' else 2*(w-87),h-63)
if __name__=='__main__':
 fig,axs=plt.subplots(1,3,figsize=(13,6))
 for ax,d in zip(axs,['da','db','ca']):ax.imshow(stats(d),cmap='terrain',vmin=-40,vmax=95);ax.set_title(d)
 plt.tight_layout();plt.savefig('quick.jpg')
