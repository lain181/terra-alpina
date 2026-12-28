package dev.terraalpina.terrain;

/** A static prevailing-wind moisture climate over the actual generated relief.
 * Sample a world-anchored 128-block lattice and continuously interpolate it;
 * neither chunk visitation order nor the number of threads can alter the field.
 * Only decoration/cover consult this cache, never buildRegion or its hydrology.
 */
public final class OrographicClimate {
    private static final int TILE = 512, SPACING = 128, NODES = TILE / SPACING + 1;
    private final long seed;
    private final TerrainGenerator terrain;
    private final RegionCache<float[]> tiles;

    public OrographicClimate(long seed, TerrainGenerator terrain) {
        this.seed=seed; this.terrain=terrain;
        tiles=new RegionCache<>(96,this::build);
    }

    private static double angle(long seed,int x,int z) {
        // Mean prevailing flow from SW toward NE; storm-track bearing varies
        // gradually on a mesoscale, not independently per block or per chunk.
        return -Math.PI/4.0 + 0.72*TerrainNoise.sample(seed+18973L,x,z,12000.0);
    }
    public static double windX(long seed,int x,int z) { return Math.cos(angle(seed,x,z)); }
    public static double windZ(long seed,int x,int z) { return Math.sin(angle(seed,x,z)); }
    private double height(int x,int z) {
        return Math.max(BiomeClimate.SEA_LEVEL,terrain.regionAt(x,z).heightAt(x,z));
    }
    private float[] build(int tx,int tz) {
        float[] result=new float[NODES*NODES];
        for(int j=0;j<NODES;j++) for(int i=0;i<NODES;i++) {
            int x=tx*TILE+i*SPACING,z=tz*TILE+j*SPACING;
            double angle=angle(seed,x,z), dx=Math.cos(angle),dz=Math.sin(angle);
            int ax=x-(int)Math.round(384*dx),az=z-(int)Math.round(384*dz);
            int bx=x-(int)Math.round(832*dx),bz=z-(int)Math.round(832*dz);
            double h=height(x,z), a=height(ax,az), b=height(bx,bz);
            double lift=Math.max(0,h-(0.68*a+0.32*b));
            double shadow=Math.max(0,Math.max(a,b)-h);
            double wet = 0.38*TerrainNoise.smooth(15,195,lift)
                -0.44*TerrainNoise.smooth(25,240,shadow);
            // Upwind ocean supplies a modest independent moisture reservoir;
            // cannot overcome a high intervening ridge by itself.
            double ocean=0.25*BiomeClimate.oceanWeight(seed,ax,az)+0.4*BiomeClimate.oceanWeight(seed,bx,bz)
                +0.35*BiomeClimate.oceanWeight(seed,x-2048*dx,z-2048*dz);
            wet += 0.16*ocean*(1-0.65*TerrainNoise.smooth(25,230,shadow));
            double fade=TerrainNoise.smooth(500,1600,Math.hypot(x,z));
            result[j*NODES+i]=(float)(wet*fade);
        }
        return result;
    }
    public double moistureAdjustment(int x,int z) {
        int tx=Math.floorDiv(x,TILE),tz=Math.floorDiv(z,TILE);
        int rx=Math.floorMod(x,TILE),rz=Math.floorMod(z,TILE);
        int i=rx/SPACING,j=rz/SPACING;
        double fx=(rx-i*SPACING)/(double)SPACING,fz=(rz-j*SPACING)/(double)SPACING;
        // Smoothstep interpolation shares node values and zero normal slope at boundaries.
        fx=fx*fx*(3-2*fx); fz=fz*fz*(3-2*fz);
        float[] q=tiles.get(tx,tz);
        return TerrainNoise.lerp(TerrainNoise.lerp(q[j*NODES+i],q[j*NODES+i+1],fx),
            TerrainNoise.lerp(q[(j+1)*NODES+i],q[(j+1)*NODES+i+1],fx),fz);
    }
    // Extra winter precipitation lowers the potential snowline a little;
    // the legacy altitude, terrain and biome offsets still dominate.
    public double snowLineAdjustment(int x,int z) { return -24*moistureAdjustment(x,z); }
}
