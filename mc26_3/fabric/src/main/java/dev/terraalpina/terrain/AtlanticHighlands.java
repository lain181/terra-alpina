package dev.terraalpina.terrain;

/** Gen22 Atlantic landscape cover: geology remains owned by the physical
 * province/height solver. Only dry habitat mass and the visual lithology change. */
public final class AtlanticHighlands {
    private static final long SALT=80800L;
    private AtlanticHighlands() {}

    /** A coherent reduction of ordinary Icelandic habitat, not an altitude or
     * geographic radius cutoff. Keep isolated true hydrothermal fields and
     * most of the immediate maritime volcanic coast. */
    public static double volcanicRetreat(long seed,double x,double z,double v) {
        if(v<.001)return 0;
        double weather=.70*TerrainNoise.sample(seed+SALT+1,x,z,2350)
                      +.30*TerrainNoise.sample(seed+SALT+2,x,z,720);
        double regional=.94*TerrainNoise.smooth(-.105,.18,weather);
        if(regional<.00001)return 0;
        double coastal=TerrainNoise.smooth(.02,.16,BiomeClimate.continentalness(seed,x,z));
        double thermal=WorldHeightField.geothermalBasinMask(seed,x,z);
        return regional*coastal*(1-TerrainNoise.smooth(.025,.12,thermal));
    }

    /** Partition-of-unity retained. This never borrows from the gen20 mountain
     * forests, Alpine terrain, or pre-existing boreal plains. Call only for dry habitat. */
    static void ecology(long seed,double x,double z,double[] p) {
        double moved=p[3]*volcanicRetreat(seed,x,z,p[3]);
        p[3]-=moved;p[1]+=moved;
    }

    /** Rich grassy glen on a gentle slope, heather on drained ridges, fern and
     * moss in humid hollows. The same coherent patch field drives cover scores,
     * grass/peat material and low undergrowth. */
    public static double meadow(long seed,int x,int z,double y,double slope,double curvature,double snow) {
        double patch=.67*TerrainNoise.sample(seed+SALT+10,x,z,225)
                    +.33*TerrainNoise.sample(seed+SALT+11,x,z,72);
        double lee=Math.clamp(-curvature*.11,-.18,.28);
        double lush=patch+lee+.12*BiomeClimate.moisture(seed,x,z);
        return TerrainNoise.smooth(-.30,.36,lush)
            *(1-TerrainNoise.smooth(.42,.84,slope))
            *(1-TerrainNoise.smooth(snow-70,snow-24,y));
    }

    /** Staffa/Skye basalt is a local coastal volcanic intrusion. Most lochs and
     * highland crags instead have grey gneiss/stone/andesite and sandstone. */
    public static boolean staffa(long seed,int x,int z,double sea,double slope,int shore) {
        return shore==BiomeClimate.SEA_LEVEL && sea>.10 && slope>.74
            && .76*TerrainNoise.sample(seed+SALT+20,x,z,760)
                +.24*TerrainNoise.sample(seed+SALT+21,x,z,145)>.51;
    }
}
