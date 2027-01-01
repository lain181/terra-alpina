#!/usr/bin/env python3
"""Read Minecraft 26.3 saved plot blocks and render paired eye-level/side views.

The rendering is an explanatory reconstruction, not a game client screenshot.
Colors render real block IDs with an intentionally simple neutral palette.
"""
import argparse
import collections
import csv
import gzip
import json
import math
import struct
import zlib
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

SPECIES = ("Ель", "Сосна", "Берёза")
FACES = (
    ((0, 0, -1), ((0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)), .76),
    ((0, 0, 1), ((0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)), .61),
    ((-1, 0, 0), ((0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)), .70),
    ((1, 0, 0), ((1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)), .85),
    ((0, -1, 0), ((0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)), .56),
    ((0, 1, 0), ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), 1.06),
)


class Nbt:
    def __init__(self, data):
        self.b = memoryview(data)
        self.i = 0

    def get(self, fmt):
        part = struct.unpack_from(">" + fmt, self.b, self.i)
        self.i += struct.calcsize(">" + fmt)
        return part[0]

    def read(self, n):
        q = self.b[self.i:self.i+n]
        self.i += n
        return q

    def string(self):
        return self.read(self.get("H")).tobytes().decode("utf-8", "replace")

    def payload(self, tag):
        if tag <= 6:
            return self.get((None, "b", "h", "i", "q", "f", "d")[tag])
        if tag == 7:
            return self.read(self.get("i"))
        if tag == 8:
            return self.string()
        if tag == 9:
            kind, n = self.get("B"), self.get("i")
            return [self.payload(kind) for _ in range(n)]
        if tag == 10:
            children = {}
            while kind := self.get("B"):
                key = self.string()
                children[key] = self.payload(kind)
            return children
        if tag in (11, 12):
            n = self.get("i")
            return struct.unpack(">" + ("i" if tag == 11 else "Q") * n,
                                 self.read(n * (4 if tag == 11 else 8)))
        raise ValueError(f"unknown NBT {tag}")

    def root(self):
        assert self.get("B") == 10
        self.string()
        return self.payload(10)


def category(block):
    key = block.split(":")[-1]
    if key.endswith("_leaves"):
        return "leaves"
    if key.endswith(("_wood", "_log", "_stem", "_hyphae")):
        return "wood"
    if key.endswith("_fence"):
        return "fence"
    return ""


class World:
    def __init__(self, region):
        self.region = region

    @lru_cache(maxsize=64)
    def nbt(self, cx, cz):
        path = self.region / f"r.{cx // 32}.{cz // 32}.mca"
        if not path.exists():
            return {}
        with path.open("rb") as fd:
            fd.seek(((cz % 32) * 32 + cx % 32) * 4)
            offset = int.from_bytes(fd.read(3), "big")
            if not offset:
                return {}
            fd.seek(offset * 4096)
            size = int.from_bytes(fd.read(4), "big")
            compression = fd.read(1)[0]
            raw = fd.read(size-1)
        if compression == 2:
            raw = zlib.decompress(raw)
        elif compression == 1:
            raw = gzip.decompress(raw)
        elif compression != 3:
            raise ValueError(f"unsupported region compression {compression}, select deflate")
        out = Nbt(raw).root()
        return out.get("Level", out)

    @lru_cache(maxsize=256)
    def section(self, cx, cy, cz):
        root = self.nbt(cx, cz)
        for sec in root.get("sections", []):
            if sec.get("Y") == cy:
                return sec.get("block_states", {})
        return {}

    def block(self, x, y, z):
        section = self.section(x//16, y//16, z//16)
        p = section.get("palette")
        if not p:
            return None
        if len(p) == 1:
            state = p[0]
        else:
            index = (y % 16) * 256 + (z % 16) * 16 + x % 16
            bits = max(4, (len(p)-1).bit_length())
            per = 64 // bits
            q = section["data"][index // per] >> (index % per * bits)
            state = p[q & ((1 << bits) - 1)]
        # 26.3 stores configured states as id/properties and represents
        # default states as an unwrapped string or a compound with an empty key.
        if isinstance(state, str):
            block, props = state, {}
        else:
            block = state.get("id", state.get("Name", state.get("")))
            props = state.get("properties", state.get("Properties", {}))
        kind = category(block or "")
        if not kind:
            return None
        if kind == "leaves" and "distance" not in props:
            props = {"distance": "7", **props}
        return block, props


def read_tree(world, x, y, z):
    out = {}
    for dy in range(49):
        for dz in range(-14, 15):
            for dx in range(-14, 15):
                b = world.block(x+dx, y+dy, z+dz)
                if b:
                    out[(dx, dy, dz)] = b
    return out


def read_placements(path):
    out = {(v,c): {} for v in ("legacy", "ecology") for c in range(3)}
    with path.open() as f:
        for row in csv.DictReader(f):
            v, c = row["version"], int(row["species"])
            if v not in ("legacy", "ecology"):
                continue
            p = tuple(int(row[k]) for k in ("x", "y", "z"))
            props = {k: row[k] for k in ("distance", "persistent") if row.get(k)}
            out[(v,c)][p] = row["block"], props
    return out


def stats(blocks):
    logs = {p for p, (b,_) in blocks.items() if category(b) == "wood"}
    leaves = {p for p, (b,_) in blocks.items() if category(b) == "leaves"}
    queue = collections.deque(logs)
    dist = {p: 0 for p in logs}
    steps = [f[0] for f in FACES]
    while queue:
        p = queue.popleft()
        for d in steps:
            q = tuple(a+b for a,b in zip(p,d))
            if q in leaves and q not in dist:
                dist[q] = dist[p] + 1
                queue.append(q)
    connected = {(0,0,0)} if (0,0,0) in logs else set()
    queue = collections.deque(connected)
    while queue:
        p = queue.popleft()
        for d in steps:
            q = tuple(a+b for a,b in zip(p,d))
            if q in logs and q not in connected:
                connected.add(q)
                queue.append(q)
    return dict(blocks=len(blocks), logs=len(logs), root_connected_logs=len(connected), leaves=len(leaves),
                supported_leaves=sum(p in dist and dist[p] <= 6 for p in leaves),
                distance_7=sum(props.get("distance") == "7" for p,(b,props) in blocks.items() if p in leaves),
                blank_below_crown=min((p[1] for p in leaves),default=-1),
                height=max((p[1] for p in blocks),default=-1) + 1,
                radius=max((max(abs(p[0]),abs(p[2])) for p in blocks),default=0))


def dot(a,b):
    return sum(x*y for x,y in zip(a,b))


def cross(a,b):
    return a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]


def sub(a,b):
    return tuple(x-y for x,y in zip(a,b))


def norm(a):
    d = math.sqrt(dot(a,a))
    return tuple(x/d for x in a)


def font(sz, bold=False):
    return ImageFont.truetype(f"/usr/share/fonts/truetype/dejavu/DejaVuSans{'-Bold' if bold else ''}.ttf", sz)


def material(block,p,mult):
    x,y,z = p
    if block.endswith("_leaves"):
        if "spruce" in block:
            base = (57,110,68)
        elif "birch" in block:
            base = (101,151,72)
        else:
            base = (95,141,62)
    elif "birch" in block:
        base = (215,205,180) if (23*x+11*z+5*y) % 11 > 1 else (118,105,87)
    elif "pale_oak" in block:
        base = (136,124,111)
    elif "stripped" in block:
        base = (168,116,75)
    elif "jungle" in block:
        base = (119,89,50)
    else:
        base = (107,76,51)
    noise = ((13*x + 19*z + 7*y + 83*x*z) % 29 - 14) / 93
    return tuple(round(max(0,min(255,c*(mult+noise)))) for c in base)


def camera(paired_height, view):
    h = paired_height
    # Both ground cameras use literal 1.65-block eye height and a shared
    # view vector within each species pair.
    c = (6, 1.65, -8) if view == "close" else (17, 0.44*h if view == "side" else 1.65, -26)
    target = (0.5, (0.32 if view == "close" else 0.44)*h, 0.5)
    forward = norm(sub(target,c))
    right = norm(cross(forward, (0,1,0)))
    up = cross(right,forward)
    def project(p):
        d = sub(p,c)
        depth = dot(d,forward)
        return dot(d,right)/depth, dot(d,up)/depth, depth
    return c, project


def panel(blocks, paired_height, width, height, view):
    c, project = camera(paired_height,view)
    baseline = project((.5,0,.5))[1]
    frame_height = paired_height * (0.70 if view == "close" else 1)
    peak = project((.5,frame_height,.5))[1]
    zoom = (height-(26 if view == "close" else 64)) / (peak-baseline) if peak > baseline else 450
    zoom = min(zoom,width*1.25)
    ymid = (peak + baseline) * 0.50
    def screen(p):
        x,y,d = project(p)
        return (round(width*.5+zoom*x),round(height*.51-zoom*(y-ymid))),d
    im = Image.new("RGB",(width,height))
    dr = ImageDraw.Draw(im)
    for y in range(height):
        t = y / height
        c1,c2 = ((142,178,204), (224,231,214))
        shade = tuple(round(v+(w-v)*t) for v,w in zip(c1,c2))
        dr.line((0,y,width,y),fill=shade)
    if view == "side":
        gx,gy = screen((0,0,0))[0]
        dr.rectangle((0,gy,width,height), fill=(127,145,98))
    else:
        # Simple level horizon (not a photographed or reconstructed landscape).
        _,gy=screen((0,0,-12))[0]
        dr.rectangle((0,gy,width,height), fill=(127,145,98))
    shadow = (102,123,83)
    for x,z in {(x,z) for x,y,z in blocks}:
        try:
            q = [screen((x+dx,0,z+dz))[0] for dx,dz in ((0,0),(1,0),(1,1),(0,1))]
        except ZeroDivisionError:
            continue
        if max(abs(x) for x,y in q)<width*5 and max(abs(y) for x,y in q)<height*5:
            dr.polygon(q,fill=shadow)
    faces = []
    for p,(b,_) in blocks.items():
        x,y,z = p
        for d,vertices,shade in FACES:
            if tuple(a+b for a,b in zip(p,d)) in blocks:
                continue
            face_center = tuple(v+0.5+dd*.5 for v,dd in zip(p,d))
            if dot(sub(c,face_center),d) <= 0.0:
                continue
            q=[screen((x+dx,y+dy,z+dz)) for dx,dy,dz in vertices]
            if any(depth <= 0.5 for pt,depth in q):
                continue
            faces.append((sum(depth for _,depth in q),[pt for pt,_ in q],material(b,p,shade)))
    for _,q,col in sorted(faces,reverse=True):
        dr.polygon(q,fill=col,outline=tuple(max(0,c-6) for c in col))
    return im


def render(trees,output,explanation,view):
    w,h=510,536
    pad,margin,title=10,24,112
    im=Image.new("RGB",(margin*2+3*w+2*pad,title+2*h+3*pad+35),(24,38,33))
    d=ImageDraw.Draw(im)
    d.text((margin,19),"Terra Alpina  /  Новая архитектура деревьев",font=font(31,True),fill=(238,242,219))
    label={
        "side": "Боковой обзор",
        "eye": "Взгляд с земли · камера на высоте 1,65 блока",
        "close": "Под кроной · взгляд снизу с 10 блоков от ствола",
    }[view]
    d.text((margin,65),label,font=font(20),fill=(175,204,182))
    for k in range(3):
        pair=[trees[(v,k)] for v in ("legacy","ecology")]
        height=max(stats(t)["height"] for t in pair)
        for i,t in enumerate(pair):
            x=margin+(w+pad)*k; y=title+(h+pad)*i
            p=panel(t,height,w,h,view)
            im.paste(p,(x,y))
            d.rounded_rectangle((x+10,y+12,x+355,y+48),radius=8,fill=(24,38,33))
            label=f"{SPECIES[k]} · {'Alpha 6' if i==0 else 'Alpha 7'}"
            d.text((x+22,y+17),label,font=font(20,True),fill=(235,242,219))
    d.text((margin,im.height-29),explanation,font=font(14),fill=(165,190,170))
    im.save(output,optimize=True)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    source=parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--region",type=Path)
    source.add_argument("--csv",type=Path)
    parser.add_argument("--out",type=Path,required=True)
    args=parser.parse_args()
    args.out.mkdir(exist_ok=True,parents=True)
    if args.region:
        w=World(args.region)
        trees={(v,c):read_tree(w,16+c*32,65,16+n*32) for n,v in enumerate(("legacy","ecology")) for c in range(3)}
        explanation="Воксели из сохранённого мира Fabric 26.3 · цветовой рендер, не скриншот клиента"
    else:
        trees=read_placements(args.csv)
        explanation="Реальные BlockState от генераторов 26.3 в контрольной плоской среде · не скриншот клиента"
    result={f"{v}-{c}":stats(b) for (v,c),b in trees.items()}
    for key,s in result.items():
        if not s["logs"] or not s["leaves"]:
            raise ValueError(f"empty tree plot {key}: {s}")
    (args.out/"metrics.json").write_text(json.dumps(result,indent=2)+"\n")
    render(trees,args.out/"alpina7-trees-eye-level.png",explanation,"eye")
    render(trees,args.out/"alpina7-trees-side.png",explanation,"side")
    render(trees,args.out/"alpina7-trees-under-canopy.png",explanation,"close")
    print(json.dumps(result,indent=2))


if __name__=="__main__":
    main()
