from inspect18 import *
for d in ['da','db','ca']:
 h,w,wet,s,r=load(d);lab,n=nd.label(wet)
 big=np.bincount(lab.ravel())[1:].argmax()+1
 if d=='ca':assert (lab[wet]==big).all() and list(np.unique(w[wet]))==list(range(64,86,3))
 else:
  assert (lab[:,0]==big).any() if d=='da' else (lab[-1,:]==big).any()
  assert s[lab==big].sum()>1000
  land,n=nd.label(~wet)
  shore=set(np.r_[land[0],land[-1],land[:,0],land[:,-1]])
  islands=[i for i,k in enumerate(np.bincount(land.ravel())) if i>0 and i not in shore and k*4>4000 and (lab[nd.binary_dilation(land==i)]==big).any()]
  print(d,'Islands >4000 blocks in window',len(islands));assert len(islands)>=2
 print(d,'connected water area',4*(lab==big).sum())
for d,x,z,stage in [('la',-5968,-6304,140),('lb',-13856,13088,77)]:
 h,w,wet,s,r=load(d)
 x0,z0,*_=areas[d]
 p=(z-z0)//8,(x-x0)//8
 assert wet[p] and w[p]==stage and not (r==2).any()
 labels,n=nd.label(wet,np.ones((3,3)))
 body=labels==labels[p]
 assert not (s[body]>0).any() and not (r[body]>0).any()
 assert (w[body]==stage).all() and not body[[0,-1],:].any() and not body[:,[0,-1]].any()
 print(d,'lake area',body.sum()*64,'nearest river',nd.distance_transform_edt(~body)[wet&(r>0)].min()*8)
