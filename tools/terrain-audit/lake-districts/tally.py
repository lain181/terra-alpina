"""Compare two complete, paired release censuses. dir contains original-SEED.tsv, new-SEED.tsv,
mega-original-SEED.tsv and mega-new-SEED.tsv. No retailer-style estimate or raw RNG counts."""
import csv,sys
from pathlib import Path
from collections import Counter
r=Path(sys.argv[1]);seeds=(1,654,12345,88599380)
def rows(label,seed):
 with (r/(label+'-'+str(seed)+'.tsv')).open() as f:return list(csv.DictReader(f,delimiter='\t'))
def counts(rs):
 sizes=Counter()
 for row in rs:
  a=int(row['area']);assert a>=16100
  sizes['normal' if a<750000 else 'large' if a<3650000 else 'mega']+=1
 return sizes
def frozen(row):return tuple(row[k] for k in ('seed','route','cellX','cellZ','x','z','centerX','centerZ','level','area','step','maxDepth'))
before,after=Counter(),Counter();rare0=rare1=0
print('seed   ordinary / large / mega in central 18432 square;    mega-only in wider 36864 square')
for s in seeds:
 o,n=rows('original',s),rows('new',s);assert {frozen(x) for x in o}<={frozen(x) for x in n}
 a,b=counts(o),counts(n);before.update(a);after.update(b)
 u,v=rows('mega-original',s),rows('mega-new',s)
 assert {frozen(x) for x in u}<={frozen(x) for x in v} and counts(v)['mega']==len(v)==sum(counts(v).values())
 rare0+=len(u);rare1+=len(v)
 print(s,tuple(a[k] for k in ('normal','large','mega')),'->',tuple(b[k] for k in ('normal','large','mega')),len(u),'->',len(v))
print('all',before,'->',after,'mega across 64 districts',rare0,'->',rare1)
