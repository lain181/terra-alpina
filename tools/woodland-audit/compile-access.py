#!/usr/bin/env python3
"""Materialize Alpha-6's two Fabric access widener methods for javac only.

Fabric applies the bundled access widener in the real game. This does not edit
or redistribute the Minecraft JAR; it emits just the compile-time headers into
an isolated directory. Do not include them in the mod artifact.
"""
import argparse
import struct
import zipfile
from pathlib import Path


def widened(data, name, descriptor):
    data = bytearray(data)
    if data[:4] != bytes.fromhex("cafebabe"):
        raise ValueError("not a class")
    u2 = lambda i: struct.unpack_from(">H", data, i)[0]
    u4 = lambda i: struct.unpack_from(">I", data, i)[0]
    cp_count = u2(8)
    cp = {}
    i, j = 10, 1
    while j < cp_count:
        tag = data[i]
        i += 1
        if tag == 1:
            size = u2(i)
            cp[j] = bytes(data[i + 2:i + 2 + size])
            i += 2 + size
        else:
            i += {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4,
                  12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}[tag]
            j += tag in (5, 6)
        j += 1
    i += 8 + u2(i + 6) * 2

    def attributes(start):
        count = u2(start)
        pos = start + 2
        for _ in range(count):
            pos += 6 + u4(pos + 2)
        return pos

    fields = u2(i)
    i += 2
    for _ in range(fields):
        i = attributes(i + 6)
    methods = u2(i)
    i += 2
    for _ in range(methods):
        if cp[u2(i + 2)] == name and cp[u2(i + 4)] == descriptor:
            flags = (u2(i) & ~0x0006) | 0x0001
            struct.pack_into(">H", data, i, flags)
            return data
        i = attributes(i + 6)
    raise ValueError("access widener target method not found")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mod_jar", type=Path)
    parser.add_argument("server_classes_jar", type=Path)
    parser.add_argument("output_classes", type=Path)
    args = parser.parse_args()
    with zipfile.ZipFile(args.mod_jar) as mod, zipfile.ZipFile(args.server_classes_jar) as mc:
        found = set()
        for line in mod.read("terra_alpina.accesswidener").splitlines():
            p = line.split()
            if len(p) != 5 or p[:2] != [b"accessible", b"method"]:
                continue
            _, _, classname, name, descriptor = p
            if (not classname.endswith((b"/TrunkPlacerType", b"/FoliagePlacerType"))
                    or name != b"<init>" or descriptor != b"(Lcom/mojang/serialization/MapCodec;)V"):
                continue
            fn = classname.decode() + ".class"
            output = args.output_classes / fn
            output.parent.mkdir(parents=True, exist_ok=True)
            output.write_bytes(widened(mc.read(fn), name, descriptor))
            found.add(fn)
        if len(found) != 2:
            raise SystemExit(f"expected the two Alpha-6 tree constructors, got {found}")
        print(f"widened {len(found)} compile-only classes")


if __name__ == "__main__":
    main()
