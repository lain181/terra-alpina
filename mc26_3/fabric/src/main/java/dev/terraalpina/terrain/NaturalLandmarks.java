package dev.terraalpina.terrain;

/**
 * Sparse dry glacial corries, following the original downhill aspect rather than
 * placing circular bowls on noise peaks. Ownership is in world coordinates;
 * adjacent regions see the same cached, immutable site.
 */
final class NaturalLandmarks {
    static final int CELL = 2560;
    private static final int MARGIN = 352;
    private static final long SALT = 17958980173L;
    private static final int WATER_BUFFER = 1;
    private static final double LOWEST_DRY = 115.0;
    private static final double[] DX = {1,.9238795325,.7071067812,.3826834324,0,-.3826834324,-.7071067812,-.9238795325,-1,-.9238795325,-.7071067812,-.3826834324,0,.3826834324,.7071067812,.9238795325};
    private static final double[] DZ = {0,.3826834324,.7071067812,.9238795325,1,.9238795325,.7071067812,.3826834324,0,-.3826834324,-.7071067812,-.9238795325,-1,-.9238795325,-.7071067812,-.3826834324};
    private static final Corrie EMPTY = new Corrie(0,0,0,0,0,0,0,0,0,0,0);
    private final long seed;
    private final HeightField.Area original;
    private final RegionCache<Corrie> sites;

    NaturalLandmarks(long seed, HeightField.Area original) {
        this.seed = seed;
        this.original = original;
        this.sites = new RegionCache<>(96, this::find);
    }

    Corrie inspect(int cellX, int cellZ) {
        Corrie c = sites.get(cellX, cellZ);
        return c == EMPTY ? null : c;
    }

    private Corrie find(int cellX, int cellZ) {
        long key = TerrainNoise.hash(seed + SALT, cellX, cellZ);
        if (TerrainNoise.unit(key) > .58) return EMPTY;
        double[] provinces = new double[4];
        Corrie best = EMPTY;
        double bestScore = 0;
        for (int i = 0; i < 7; i++) {
            long h = TerrainNoise.hash(key, i, 618143);
            int x = cellX * CELL + MARGIN + (int)Long.remainderUnsigned(h, CELL - 2 * MARGIN);
            int z = cellZ * CELL + MARGIN + (int)Long.remainderUnsigned(h >>> 25, CELL - 2 * MARGIN);
            if ((long)x * x + (long)z * z < 3200L * 3200L || BiomeClimate.oceanWeight(seed,x,z) > .04) continue;
            BiomeClimate.provinceWeights(seed,x,z,provinces);
            if (provinces[0] + provinces[1] < .76) continue;
            // No regional terrain cache or post-hydrology hook is entered while choosing a site.
            HeightField f = original.forArea(x - MARGIN, z - MARGIN, x + MARGIN, z + MARGIN);
            double middle = f.elevation(x,z);
            if (middle < 148 || middle > 414) continue;
            double length = 128 + 60 * TerrainNoise.unit(TerrainNoise.hash(h,2,4));
            double width = 89 + 47 * TerrainNoise.unit(TerrainNoise.hash(h,2,5));
            double[] ring = new double[16];
            for (int k = 0; k < ring.length; k++) ring[k] = at(f,x,z,DX[k],DZ[k],length);
            for (int k = 0; k < ring.length; k++) {
                double head = ring[(k+8)&15], mouth = ring[k];
                double left = ring[(k+4)&15], right = ring[(k+12)&15];
                double drop = middle - mouth, rise = head - middle;
                if (drop < 26 || drop > 108 || rise < 21 || rise > 136 || mouth < 116) continue;
                if (left < mouth + 10 || right < mouth + 10 || Math.max(left,right) < middle - 7) continue;
                double downstream = at(f,x,z,DX[k],DZ[k],length * 1.50);
                if (downstream > mouth + 9) continue; // a crest beyond the lip is not an outlet
                // Compare actual original flank relief; at equal suitability, prefer sheltered N/NE aspect.
                double score = Math.min(1.0,drop/48) + Math.min(1.0,rise/51)
                        + .35 * Math.min(1.0, (Math.min(left,right)-mouth)/44)
                        + .11 * Math.max(0, .45 * DX[k] - .89 * DZ[k]);
                if (score <= bestScore) continue;
                double depth = 22 + TerrainNoise.unit(TerrainNoise.hash(h,3,7)) * 14;
                double floor = Math.max(mouth + 8, middle - depth);
                if (floor > middle - 15) continue;
                Corrie proposal = new Corrie(x,z,DX[k],DZ[k],length,width,floor,(floor-mouth-2)/length,
                        depth + 12, TerrainNoise.sample(seed + SALT, x,z,150) * .19, h);
                if (!preservesOpenMouth(f, proposal)) continue;
                bestScore = score;
                best = proposal;
            }
        }
        return best;
    }

    private boolean preservesOpenMouth(HeightField f, Corrie c) {
        double floor = Double.POSITIVE_INFINITY;
        for (int i=0; i<=9; i++) {
            double t = i*.125*c.length;
            int x = (int)Math.round(c.x+c.dx*t), z = (int)Math.round(c.z+c.dz*t);
            double before = f.elevation(x,z);
            double river = WorldHeightField.riverInfluenceMask(seed,x,z);
            double carved = before-c.cutAt(x,z,before)*(1-TerrainNoise.smooth(.04,.31,river));
            // Do not scoop out a closed pit behind a downstream lip we cannot
            // alter because it belongs to a watershed. Leave the site alone.
            if (carved>floor+4.0) return false;
            floor=Math.min(floor,carved);
        }
        return true;
    }

    private static double at(HeightField f, int x, int z, double dx, double dz, double radius) {
        return f.elevation((int)Math.round(x+dx*radius),(int)Math.round(z+dz*radius));
    }

    void apply(int x0, int z0, int spacing, int size, float[] height, short[] water) {
        int x1 = x0 + (size-1)*spacing, z1 = z0 + (size-1)*spacing;
        for (int cz = Math.floorDiv(z0,CELL); cz <= Math.floorDiv(z1,CELL); cz++) {
            for (int cx = Math.floorDiv(x0,CELL); cx <= Math.floorDiv(x1,CELL); cx++) {
                Corrie c = inspect(cx,cz);
                if (c == null) continue;
                // The rectangular bounds contain all nonzero rotated samples (only a broad phase).
                int r = (int)Math.ceil(Math.hypot(c.length,c.width*1.35)) + 8;
                if (c.x+r < x0 || c.x-r > x1 || c.z+r < z0 || c.z-r > z1) continue;
                int loX = Math.max(WATER_BUFFER, Math.floorDiv(c.x-r-x0, spacing));
                int hiX = Math.min(size-1-WATER_BUFFER,Math.floorDiv(c.x+r-x0,spacing));
                int loZ = Math.max(WATER_BUFFER, Math.floorDiv(c.z-r-z0, spacing));
                int hiZ = Math.min(size-1-WATER_BUFFER,Math.floorDiv(c.z+r-z0,spacing));
                for (int j=loZ; j<=hiZ; j++) for (int i=loX; i<=hiX; i++) {
                    int n=j*size+i;
                    if (height[n]<=LOWEST_DRY+4 || water[n]!=0) continue;
                    int x=x0+i*spacing, z=z0+j*spacing;
                    double carve=c.cutAt(x,z,height[n]);
                    if (carve<=.025 || BiomeClimate.oceanWeight(seed,x,z)>.06 || hasWater(water,size,i,j)) continue;
                    // Fade out toward any routed stream, including dry channel shoulders.
                    double inland=1-TerrainNoise.smooth(.04,.31,WorldHeightField.riverInfluenceMask(seed,x,z));
                    if (inland <= 0) continue;
                    height[n]=(float)Math.max(LOWEST_DRY,height[n]-carve*inland);
                }
            }
        }
    }

    private static boolean hasWater(short[] water, int size, int i, int j) {
        for(int z=j-WATER_BUFFER;z<=j+WATER_BUFFER;z++) {
            for(int x=i-WATER_BUFFER;x<=i+WATER_BUFFER;x++) if(water[z*size+x]>0) return true;
        }
        return false;
    }

    record Corrie(int x, int z, double dx, double dz, double length, double width,
                  double floor, double grade, double maxCut, double skew, long salt) {
        double cutAt(int wx, int wz, double before) {
            double u=((wx-x)*dx+(wz-z)*dz)/length;
            if (u<=-1 || u>=1) return 0;
            double v=(-(wx-x)*dz+(wz-z)*dx)/width;
            double sweep=.57+.43*TerrainNoise.smooth(-.89,-.32,u);
            double cross=Math.abs(v-skew*u)/sweep;
            if (cross>=1.08) return 0;
            double head=TerrainNoise.smooth(-1,-.52,u);
            double mouth=1-TerrainNoise.smooth(.21,1,u);
            double sides=1-TerrainNoise.smooth(.54,1.08,cross);
            // An uneven, increasingly shallow talus apron approaches the side walls.
            double talus=5.5*TerrainNoise.smooth(.37,.99,cross);
            double micro=1.2*TerrainNoise.sample(salt,wx,wz,28);
            double target=floor-grade*length*u+talus+micro;
            return Math.min(maxCut,Math.max(0,before-target))*head*mouth*sides;
        }
    }
}
