package dev.terraalpina.terrain;

/** Local Gen22 coastline corrections; no seed-specific sites or global coordinate compression.
 *  Existing shores broaden into shallow water, skerries use one coherent rock envelope,
 *  and soft distance exclusions preserve inherited river mouths and drowned glacial cuts.
 */
final class CompactCoastalRelief {
    static double freedom(double x,double z,double sea,double[] river,CoastalTroughs troughs) {
        double geographic=TerrainNoise.smooth(.26,.42,sea);
        double wetland=Math.max(river[2],river[3]);
        double mouth=TerrainNoise.smooth(river[1]*3.2+40,river[1]*6+140,river[0]);
        double f=geographic*mouth*(1-wetland);
        if(f<=0)return 0;
        if(troughs!=null)f*=1-TerrainNoise.smooth(0,.22,troughs.inlet(x,z));
        return f;
    }

    static double shoreWeight(long seed,double x,double z,double sea,double freedom) {
        // A modest projection of shallow benches toward the water, strongly
        // tapered at both ends. Slope/hill amplitude and deep ocean unchanged.
        double middle=TerrainNoise.smooth(.28,.49,sea)*(1-TerrainNoise.smooth(.48,.60,sea));
        double ledge=.75+.25*TerrainNoise.sample(seed+66331,x,z,920);
        return sea-.205*ledge*middle*freedom;
    }

    static double shelfRelief(double floor,double island,double peakHeight,double flatStack,double continentalness) {
        // One rock envelope, not two independently emergent island fields.
        // Fine rock stacks fade out wherever a larger resistant core owns the surface.
        double stack=(1-TerrainNoise.smooth(.12,.37,island))*flatStack*16
            *TerrainNoise.smooth(-.62,-.43,continentalness);
        return floor + island*peakHeight+stack;
    }

    private CompactCoastalRelief() {}
}
