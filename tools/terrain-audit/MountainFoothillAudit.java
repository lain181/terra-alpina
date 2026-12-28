package dev.terraalpina.terrain;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Real generator A/B for the starter-massif cut. Run with the 26.3 terrain
 * classes on the classpath:
 * MountainFoothillAudit SEED STANDARD OUTDIR [all|grid|rays|seams].
 * The actual RegionMap heights, not a standalone or conceptual height model.
 */
public final class MountainFoothillAudit {
    private static final int GRID_RADIUS=2500, GRID_STEP=24, RAY_RADIUS=3800, BEARINGS=16;
    private static final double EPS=1e-4;
    private final TerrainGenerator before, after;
    private final WorldgenConfig.Quality quality;
    private final Path output;
    private final long seed;
    private int count=0, wet=0, changed=0, errors=0;

    private MountainFoothillAudit(long seed,WorldgenConfig.Quality q,Path output) throws Exception {
        this.seed=seed;this.quality=q;this.output=output;Files.createDirectories(output);
        this.before=new TerrainGenerator(seed,new WorldgenConfig(q,196,WorldgenConfig.ECOSYSTEMS));
        this.after=new TerrainGenerator(seed,new WorldgenConfig(q,196,WorldgenConfig.NATURAL_MASSIFS));
    }

    private void sample(PrintWriter csv,int dir,int step,int x,int z) {
        RegionMap a=before.regionAt(x,z),b=after.regionAt(x,z);
        double h=a.heightAt(x,z), k=b.heightAt(x,z);
        int w=a.waterAt(x,z),q=b.waterAt(x,z);
        if(w!=q||(w>h)!=(q>k)||(w>h&&Math.abs(h-k)>EPS))errors++;
        if(w>h)wet++;
        if(Math.abs(h-k)>EPS)changed++;
        count++;
        csv.printf(Locale.ROOT,"%d,%d,%d,%d,%.5f,%.5f,%d,%d%n",dir,step,x,z,h,k,w,q);
    }

    private void grid() throws Exception {
        try(var csv=new PrintWriter(Files.newBufferedWriter(output.resolve("grid-"+seed+"-"+quality+".csv")))) {
            csv.println("bearing,radius,x,z,before,after,waterBefore,waterAfter");
            for(int z=-GRID_RADIUS;z<=GRID_RADIUS;z+=GRID_STEP)
                for(int x=-GRID_RADIUS;x<=GRID_RADIUS;x+=GRID_STEP)sample(csv,-1,-1,x,z);
        }
    }

    private void rays() throws Exception {
        try(var csv=new PrintWriter(Files.newBufferedWriter(output.resolve("rays-"+seed+"-"+quality+".csv")))) {
            csv.println("bearing,radius,x,z,before,after,waterBefore,waterAfter");
            for(int k=0;k<BEARINGS;k++) {
                double angle=k*Math.PI*2/BEARINGS;
                for(int r=0;r<=RAY_RADIUS;r++)sample(csv,k,r,(int)Math.round(r*Math.cos(angle)),(int)Math.round(r*Math.sin(angle)));
            }
        }
    }

    private void seams() {
        int n=0,wetPoints=0,stageMismatch=0;double greatest=0,baseMax=0,newMax=0;
        int worstX=0,worstZ=0;
        for(int ix=-6;ix<7;ix++)for(int iz=-6;iz<7;iz++) {
            int x=ix*512,z=iz*512;
            if(Math.hypot(x,z)<900||Math.hypot(x,z)>3700)continue;
            for(int d=12;d<500;d+=16)for(int off=-quality.spacing;off<=quality.spacing;off+=quality.spacing)for(int axis=0;axis<2;axis++) {
                int xx=x+(axis==0?off:d),zz=z+(axis==0?d:off);
                int ax=x+(axis==0?-1:d),az=z+(axis==0?d:-1);
                int bx=x+(axis==0?1:d), bz=z+(axis==0?d:1);
                double a=before.regionAt(ax,az).heightAt(xx,zz)-before.regionAt(bx,bz).heightAt(xx,zz);
                double b=after.regionAt(ax,az).heightAt(xx,zz)-after.regionAt(bx,bz).heightAt(xx,zz);
                double delta=Math.abs(a-b);
                if(delta>greatest){greatest=delta;worstX=xx;worstZ=zz;}
                baseMax=Math.max(baseMax,Math.abs(a));newMax=Math.max(newMax,Math.abs(b));
                int w=before.regionAt(xx,zz).waterAt(xx,zz),q=after.regionAt(xx,zz).waterAt(xx,zz);
                if(w>0)wetPoints++;if(w!=q)stageMismatch++;
                n++;
            }
        }
        System.out.printf(Locale.ROOT,"seam %d pairs wet-stage controls %d mismatch %d, original max %.7f new max %.7f additional %.7f at (%d,%d)%n",n,wetPoints,stageMismatch,baseMax,newMax,greatest,worstX,worstZ);
        if(stageMismatch!=0||greatest>0.001)errors++;
    }

    public static void main(String[] args) throws Exception {
        MountainFoothillAudit a=new MountainFoothillAudit(Long.parseLong(args[0]),WorldgenConfig.Quality.valueOf(args[1]),Path.of(args[2]));
        String mode=args.length>3?args[3]:"all";
        if(mode.equals("all")||mode.equals("grid"))a.grid();
        if(mode.equals("all")||mode.equals("rays"))a.rays();
        if(mode.equals("all")||mode.equals("seams"))a.seams();
        System.out.printf(Locale.ROOT,"seed %d %s samples %d, changed %d, wet %d, errors %d%n",a.seed,a.quality,a.count,a.changed,a.wet,a.errors);
        if(a.errors!=0)throw new AssertionError("water or shared seam regression");
    }
}
