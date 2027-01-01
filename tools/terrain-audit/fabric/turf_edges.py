"""Report straight, axis-aligned material edges using a paired block CSV.
Measured in existing grid edges, not blocks added to the terrain; expects step=1.
Use on the same site before and after. Long edges alone do not prove a bug."""
import argparse, csv
from collections import defaultdict
def longest(rows, field):
    pts={(int(v["x"]),int(v["z"])):v[field].split("[")[0]=="minecraft:grass_block" for v in rows}
    runs=[]
    for dx,dz in ((1,0),(0,1)):
        axes=defaultdict(list)
        for (x,z),v in pts.items():
            n=x+dx,z+dz
            if n in pts and v!=pts[n]:axes[x+1 if dx else z+1].append(z if dx else x)
        for axis, coords in axes.items():
            seq=sorted(coords);start=last=seq[0]
            for at in seq[1:]+[10**15]:
                if at!=last+1:runs.append((last-start+1,axis,start,last,"X" if dx else "Z"));start=at
                last=at
    return sorted(runs,reverse=True)
def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("csv");p.add_argument("--site",default="river");p.add_argument("--check-case",action="store_true");a=p.parse_args()
    with open(a.csv,encoding="utf-8",newline="") as f:rows=[r for r in csv.DictReader(f) if r["site"]==a.site]
    if not rows:raise ValueError("No matching observations")
    for field in ("alpha5","alpha6"):
        seq=longest(rows,field);grid=[v for v in seq if not(v[1]%8)];print(field,"longest edges",seq[:3],"on 8-block lattice",grid[:5])
        if field=="alpha6" and a.check_case and sum(edge[0]>=8 for edge in grid)>=3:raise AssertionError("Repeated 8-aligned turf steps at regression site")
if __name__=="__main__":main()
