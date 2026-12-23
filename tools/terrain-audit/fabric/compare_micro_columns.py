"""Compare exact run-length encoded production columns captured by MicroColumnCapture.
Only a solid material at the old top may differ. All other stored blocks, water and
both queried heightmaps must match, even when capture order/dictionary IDs differ."""
import argparse, csv, gzip, struct
from collections import Counter
from pathlib import Path

def read_capture(path):
    def palette(parent):
        return {int(i): s for i, s in (l.split("\t") for l in (parent / "palette.tsv").read_text().splitlines())}
    ids = palette(path.parent)
    data = gzip.decompress(path.read_bytes()); off = 0
    def take(fmt):
        nonlocal off
        values = struct.unpack_from(fmt, data, off); off += struct.calcsize(fmt)
        return values
    w, step, x, z = take(">4i"); rows = {}
    for _ in range(w*w):
        j, floor, surface = take(">ihh"); runs = []; pos = -64
        while True:
            (size,) = take(">H")
            if not size: break
            (block,) = take(">H"); pos += size; runs.append((pos, ids[block]))
        if pos != 704 or j in rows: raise ValueError("Malformed column")
        rows[j] = floor, surface, runs
    if off != len(data): raise ValueError("Trailing bytes")
    return (w, step, x, z), rows

def compare(a, b, writer, site):
    ha, left = read_capture(a); hb, right = read_capture(b)
    if ha != hb or left.keys() != right.keys(): raise ValueError("Mismatched sites")
    w, step, x, z = ha; changed = Counter()
    for j in sorted(left):
        h, surf, lr = left[j]; hh, ss, rr = right[j]
        if (h,surf) != (hh,ss): raise AssertionError((site,j,"heightmap",h,hh,surf,ss))
        il = ir = 0; y = -64; before = after = None
        while y<704:
            end = min(lr[il][0], rr[ir][0]); u,v = lr[il][1],rr[ir][1]
            if y<=h<end: before,after = u,v
            if u!=v:
                if y!=h or end!=h+1 or any(k.split("[",1)[0] in {"minecraft:water","minecraft:air","minecraft:lava","minecraft:cave_air"} for k in (u,v)):
                    raise AssertionError((site,j,y,end,u,v,"non-top or fluid change"))
                changed[(u,v)]+=1
            if end==lr[il][0]:il+=1
            if end==rr[ir][0]:ir+=1
            y=end
        if writer: writer.writerow([site,x+step*(j%w),z+step*(j//w),h,surf,before,after])
    return len(left),changed

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("before",type=Path);p.add_argument("after",type=Path)
    p.add_argument("--csv",type=Path);p.add_argument("--identical",action="store_true",help="require every top ID unchanged (order / older-generation checks)")
    a=p.parse_args();count=total=0
    out=a.csv.open("w",newline="",encoding="utf-8") if a.csv else None
    try:
        w=csv.writer(out) if out else None
        if w:w.writerow(["site","x","z","floor","surface","alpha5","alpha6"])
        files=sorted(a.before.glob("*.bin.gz"))
        if not files or {f.name for f in files}!={f.name for f in a.after.glob("*.bin.gz")}:raise ValueError("mismatched or empty capture")
        for f in files:
            site=f.name.split(".")[0];n,ch=compare(f,a.after/f.name,w,site);k=sum(ch.values())
            if (a.identical or site.startswith("control-")) and k:raise AssertionError((site,"unexpected replacements",ch.most_common(3)))
            count+=n;total+=k;print(f"{site}: {k}/{n} top replacements, {ch.most_common(3)}")
        print(f"PASS: {count} columns / {count*768} existing positions, {total} solid top changes; zero changed water, heightmaps or other blocks (before decoration).")
    finally:
        if out:out.close()
if __name__=="__main__":main()
