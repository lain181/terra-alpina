package dev.terraalpina.terrain;

/** Calibrate the vertical exaggeration of an inherited landscape.
 * The same strictly increasing C2 map applies to every completed elevation:
 * not a spatially localized cut, smoothing pass, terrace, or noise stamp.
 * Mountains retain their horizontal axes and all inherited glacial valleys,
 * lake shorelines, watershed paths and relief ordering. Low valleys and
 * regular river stages are unchanged; middle flanks rise more gradually;
 * sharp upper silhouettes keep their old height gradient. High water stages
 * are transformed with their ground support; integer rounding <=.5 block.
 */
final class AlpineReliefProfile {
    private static final double COMPRESSION=0.40, LOW=135.0;
    private AlpineReliefProfile() {}

    // Integral of smoothstep(lo,hi,h); difference of integrated ramps gives
    // a strictly monotone height curve with smooth shoulder transitions.
    private static double hinge(double h,double lo,double hi) {
        if(h<=lo)return 0;
        if(h>=hi)return h-(lo+hi)*.5;
        double t=(h-lo)/(hi-lo);
        return (hi-lo)*t*t*t*(1-.5*t);
    }

    static double elevation(double inherited) {
        if(inherited<=LOW)return inherited;
        return inherited-COMPRESSION*(hinge(inherited,LOW,205)-hinge(inherited,360,475));
    }

    static int stage(int inherited) {
        return inherited<=LOW ? inherited : (int)Math.round(elevation(inherited));
    }

    /** Apply identical <.5-block stage rounding adjustment to both sides of
     * an inherited high-water support. Wet columns remain wet, inherited
     * dry corners in the water lattice remain dry in Minecraft block space. */
    static double ground(double inherited,int inheritedStage) {
        if(inheritedStage<=LOW)return elevation(inherited);
        return stage(inheritedStage)+(elevation(inherited)-elevation(inheritedStage));
    }
}
