package dev.terraalpina.terrain;
/** Only the current Fabric terrain opts in; the older shared releases keep their old ranges. */
final class AlpinaRidgeFabric {
    static GlacialRanges ranges(long seed,GlacialValley valley,int generation) {
        if(generation!=17)return new GlacialRanges(seed,valley,generation);
        // Called only by buildCell(), concurrently, so province scratch is local to the thread.
        ThreadLocal<double[]> scratch=ThreadLocal.withInitial(()->new double[4]);
        return new GlacialRanges(seed,valley,generation,(x,z)->{
            double[] w=scratch.get();BiomeClimate.provinceWeights(seed,x,z,w);
            double rocky=TerrainNoise.smooth(.35,.8,w[0]+w[1]);
            // Do not rotate ranges in the handcrafted headwater neighborhood.
            // Suppress graph replacement at the owner; existing heads themselves are never changed.
            double fromHome=TerrainNoise.smooth(3000,4700,Math.hypot(x,z));
            return fromHome*rocky*(1-TerrainNoise.smooth(.18,.7,BiomeClimate.oceanWeight(seed,x,z)));
        });
    }
    private AlpinaRidgeFabric(){}
}
