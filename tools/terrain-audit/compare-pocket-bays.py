"""Compare PocketBayColumns grids; each 4-neighbour newly wet pixel must reach
OLD ocean water. A continuous raw seaward transect alone is not proof of this."""
import struct,sys,math
from pathlib import Path
from collections import deque
def test(root,sites):
    N=193; PASS=True;tot=[0]*4
    for line in Path(sites).read_text().splitlines():
        if not line.startswith("BAY "):continue
        _,seed,ix,iz,X,Z,nx,nz,W,R=line.split();cx,cz=round(float(X)),round(float(Z));nx,nz=float(nx),float(nz)
        name=f"{seed}_{cx}_{cz}.bin"
        b,c=([*struct.iter_unpack(">hh",(root/(d+"grid")/name).read_bytes())] for d in ("base","new"))
        if len(b)!=N*N or len(c)!=N*N:raise ValueError("incomplete column map")
        wb=[w>h for h,w in b];wc=[w>h for h,w in c]
        new={i for i in range(len(b)) if wc[i] and not wb[i]}
        lost={i for i in range(len(b)) if not wc[i] and wb[i]}
        # Start ONLY from real old-and-new wet columns aimed out to sea, well outside cut.
        init=[i for i,(h,w) in enumerate(b) if wb[i] and wc[i] and w==64 and h<60
              and (i%N-96)*nx+(i//N-96)*nz>72 and abs(-(i%N-96)*nz+(i//N-96)*nx)<20]
        wet=set(init);q=deque(wet)
        while q:
            i=q.popleft();x,z=i%N,i//N
            for j in (i-1 if x else -1,i+1 if x<N-1 else -1,i-N if z else -1,i+N if z<N-1 else -1):
                if j>=0 and wc[j] and j not in wet:wet.add(j);q.append(j)
        outside=new-wet
        depths=sorted(c[i][1]-c[i][0] for i in new)
        maxdepth=max(depths,default=0);median=depths[len(depths)//2] if depths else 0
        sh=[abs(b[i][0]-c[i][0]) for i in range(N*N) if abs((i%N-96)*4*(-nz)+(i//N-96)*4*nx)>float(W)+65]
        print(f"{seed} ({cx},{cz}) newWet={len(new)} orphans={len(outside)} lost={len(lost)} anchorWet={len(init)} newDepthMedMax={median}/{maxdepth} maxChangeBeyondFlanks={max(sh)}")
        ok=len(init)>0 and len(new)>0 and not lost and not outside and median<=5 and maxdepth<=10 and max(sh)<=1
        PASS &=ok
        for i,k in enumerate([len(new),len(outside),len(lost),1]):tot[i]+=k
    print(f"Totals new/orphan/lost/sites={tot}; finite grid at 4-block spacing; not a global water simulation");return PASS and tot[3]>0
if __name__=="__main__":
    if not test(Path(sys.argv[1]),sys.argv[2]):raise SystemExit(1)
