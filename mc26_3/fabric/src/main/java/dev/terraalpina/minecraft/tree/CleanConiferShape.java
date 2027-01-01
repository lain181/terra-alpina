package dev.terraalpina.minecraft.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** A straight, narrow stem inside a crown adapted from hand-built spruce foliage.
 * No side logs, branch sockets, exposed woody twigs, added blocks, or persistent leaves. */
final class CleanConiferShape {
    // Encodings >= this value are not used by the historic WoodlandShape tufts.
    private static final int MARK = 1 << 20;
    enum Form {
        ALPINE(9, 7, 10, 9, 6, 0, 1), BRANCHED(1, 2, 7, 9, 11), DENSE(9, 10, 8, 9, 10, 7, 2),
        YOUNG(6, 12, 6, 12, 4, 5), TOWER(0, 2, 3, 8, 10, 11),
        WIND(5, 6, 8, 12), SLOPE(0, 5, 6, 7, 12);
        final int[] outlines;
        Form(int... outlines) { this.outlines = outlines; }
    }
    record Profile(int treeHeight, int bare, int stemTop, int pattern, int symmetry) {
        int token(int y) {
            if (y < bare || y > stemTop) throw new IllegalArgumentException("not a stem anchor: " + y);
            int last = CleanConiferTemplates.ROWS[pattern].length / 16 - 1;
            int source = Math.round(last * (float)(y - bare) / (treeHeight - 1 - bare));
            int cap = y == stemTop ? treeHeight - 1 - stemTop : 0;
            // A few lower foliage tips hang below the first broad whorl only when there is clearance.
            return MARK | (y == bare && bare == 2 ? (1 << 17) : 0)
                    | (pattern << 12) | (symmetry << 9) | (source << 3) | cap;
        }
    }
    static Profile profile(Form form, int height, long seed) {
        var rng = new SplittableRandom(seed);
        int h = Math.clamp(height, 7, 48);
        int bare = h < 16 ? 1 : 1 + rng.nextInt(2);
        int cap = h < 15 ? 2 : h < 24 ? 3 : 4;
        return new Profile(h, bare, h - 1 - cap, form.outlines[rng.nextInt(form.outlines.length)], rng.nextInt(8));
    }
    static boolean matches(int tag) { return tag >= MARK; }

    // The top section contains several leaf-only layers, including a one-block terminal bud.
    // For each other layer the nearest log is the actual center of that layer.
    // FoliagePlacer runs a second six-neighbour flood in the real world to respect obstacles.
    static List<WoodlandShape.Point> slice(int tag) {
        byte[] pattern = CleanConiferTemplates.ROWS[(tag >>> 12) & 15];
        int sym = tag >>> 9 & 7, src = tag >>> 3 & 63, cap = tag & 7, last = pattern.length / 16 - 1;
        List<WoodlandShape.Point> points = new ArrayList<>();
        for (int dy = 0; dy <= cap; dy++) {
            int layer = cap == 0 ? src : src + Math.round((last - src) * (float)dy / cap);
            if (dy > 0) points.add(new WoodlandShape.Point(0, dy, 0));
            if (cap > 0 && dy == cap) continue;
            for (int z = -5; z <= 5; z++) {
                for (int x = -5; x <= 5; x++) {
                    int dist = Math.abs(x) + Math.abs(z);
                    if (dist == 0 || dist + dy > 6) continue;
                    int bit = (z+5)*11 + (x+5);
                    // Surround the full logs; leave the outer natural variation alone.
                    if (!(dist == 1 && dy == 0)
                        && ((pattern[layer*16 + (bit >>> 3)] >>> (bit & 7)) & 1) == 0) continue;
                    int rx = (sym & 4) == 0 ? x : -x, rz = z;
                    switch (sym & 3) {
                        case 1 -> { int t = rx; rx = -rz; rz = t; }
                        case 2 -> { rx = -rx; rz = -rz; }
                        case 3 -> { int t = rx; rx = rz; rz = -t; }
                    }
                    points.add(new WoodlandShape.Point(rx,dy,rz));
                    // Three or four tips, not a flat disc or an entire lower blob.
                    if ((tag & (1 << 17)) != 0 && dy == 0 && dist >= 3 && dist <= 5
                          && Math.floorMod(x*13 + z*17 + src, 7) == 0)
                        points.add(new WoodlandShape.Point(rx,-1,rz));
                }
            }
        }
        return points;
    }
    private CleanConiferShape() {}
}
