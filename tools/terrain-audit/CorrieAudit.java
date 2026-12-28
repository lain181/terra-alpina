package dev.terraalpina.terrain;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;

/** Actual Fabric 26.3 terrain-core audit, no Minecraft classes or hand-authored surfaces. */
public final class CorrieAudit {
    private record Case(long seed,int x,int z) {}
    private static final Case[] CASES={new Case(1,4071,-6980),new Case(6437427750436655120L,2995,-1613),new Case(6437427750436655120L,613,-3472),new Case(77777,-5865,7314)};
    private static TerrainGenerator terrain(long seed, int generation, WorldgenConfig.Quality quality) {
        return new TerrainGenerator(seed,new WorldgenConfig(quality,64,generation));
    }
    public static void main(String[] args) throws Exception {
        var quality=args.length>1 ? WorldgenConfig.Quality.valueOf(args[1]) : WorldgenConfig.Quality.STANDARD;
        Path out=args.length==0 ? null : Path.of(args[0]);
        if(out!=null) Files.createDirectories(out);
        int totalChanges=0,totalWet=0,totalSeams=0;
        int seamOffset=quality.spacing;
        for (Case test:CASES) {
            var base=terrain(test.seed,17,quality);
            var next=terrain(test.seed,18,quality);
            var f=new WorldHeightField(test.seed,AlpinaRidgeFabric.ranges(test.seed,GlacialValley.fromSeed(test.seed),18),true);
            var c=new NaturalLandmarks(test.seed,f::forArea).inspect(Math.floorDiv(test.x,NaturalLandmarks.CELL),Math.floorDiv(test.z,NaturalLandmarks.CELL));
            verify(c!=null && c.x()==test.x && c.z()==test.z,"Missing deterministic corrie site");
            int half=288,step=8,changed=0,wetCount=0,wetChanged=0,waterMismatch=0,newWet=0,raised=0,seam=0;
            double maxCut=0,maxRaise=0,maxSeam=0;
            int grid=2*half/step+1; double[] after=new double[grid*grid];
            int minX=test.x-half,maxX=test.x+half,minZ=test.z-half,maxZ=test.z+half;
            List<int[]> keys=new ArrayList<>();
            for(int z=Math.floorDiv(minZ,512);z<=Math.floorDiv(maxZ,512);z++) {
                for(int x=Math.floorDiv(minX,512);x<=Math.floorDiv(maxX,512);x++) keys.add(new int[]{x*512+16,z*512+16});
            }
            for(int[] k:keys) base.regionAt(k[0],k[1]);
            Collections.reverse(keys);
            for(int[] k:keys) next.regionAt(k[0],k[1]);
            try(PrintWriter csv=out==null?null:new PrintWriter(Files.newBufferedWriter(out.resolve("corrie-"+test.seed+"-"+test.x+"-"+test.z+".csv")))) {
                if(csv!=null) csv.println("x,z,before,after,water");
                for(int z=minZ; z<=maxZ; z+=step) for(int x=minX;x<=maxX;x+=step) {
                    RegionMap a=base.regionAt(x,z), b=next.regionAt(x,z);
                    double h=a.heightAt(x,z), k=b.heightAt(x,z);
                    after[(z-minZ)/step*grid+(x-minX)/step]=k;
                    int w=a.waterAt(x,z), q=b.waterAt(x,z);
                    boolean wet=w>h;
                    if(w!=q) waterMismatch++;
                    if((q>k)!=wet)newWet++;
                    if(wet) {wetCount++;if(h!=k) wetChanged++;}
                    if(Math.abs(h-k)>.03) changed++;
                    if(k>h+.03)raised++;
                    maxCut=Math.max(maxCut,h-k); maxRaise=Math.max(maxRaise,k-h);
                    if(csv!=null) csv.printf(java.util.Locale.ROOT,"%d,%d,%.5f,%.5f,%d%n",x,z,h,k,w);
                }
            }
            for(int x=((minX+511)>>9)<<9;x<maxX;x+=512) for(int z=minZ+16;z<=maxZ-16;z+=step) {
                for(int dx=-seamOffset;dx<=seamOffset;dx+=seamOffset) {
                    double a=base.regionAt(x-1,z).heightAt(x+dx,z)-base.regionAt(x+1,z).heightAt(x+dx,z);
                    double b=next.regionAt(x-1,z).heightAt(x+dx,z)-next.regionAt(x+1,z).heightAt(x+dx,z);
                    maxSeam=Math.max(maxSeam,Math.abs(a-b));seam++;
                }
            }
            for(int z=((minZ+511)>>9)<<9;z<maxZ;z+=512) for(int x=minX+16;x<=maxX-16;x+=step) {
                for(int dz=-seamOffset;dz<=seamOffset;dz+=seamOffset) {
                    double a=base.regionAt(x,z-1).heightAt(x,z+dz)-base.regionAt(x,z+1).heightAt(x,z+dz);
                    double b=next.regionAt(x,z-1).heightAt(x,z+dz)-next.regionAt(x,z+1).heightAt(x,z+dz);
                    maxSeam=Math.max(maxSeam,Math.abs(a-b));seam++;
                }
            }
            System.out.printf(java.util.Locale.ROOT,"%s seed %d @ (%d,%d), %.0fx%.0f half axes: %d changed, max cut %.2f, %d raised (max %.3f detail response), %d wet controls, w mismatch %d, wet h changes %d, wet-class mismatch %d, seam %d max extra %.7f%n",quality,test.seed,test.x,test.z,c.length(),c.width(),changed,maxCut,raised,maxRaise,wetCount,waterMismatch,wetChanged,newWet,seam,maxSeam);
            if(out!=null) try(PrintWriter csv=new PrintWriter(Files.newBufferedWriter(out.resolve("corrie-profile-"+test.seed+"-"+test.x+"-"+test.z+".csv")))) {
                csv.println("along,before,after");
                for(int l=-260;l<=260;l+=4) {
                    int x=(int)Math.round(c.x()+c.dx()*l), z=(int)Math.round(c.z()+c.dz()*l);
                    csv.printf(java.util.Locale.ROOT,"%d,%.6f,%.6f%n",l,base.regionAt(x,z).heightAt(x,z),next.regionAt(x,z).heightAt(x,z));
                }
            }
            verify(openToBorder(after,grid,5.0),"Corrie centre has no downhill outlet within 5 blocks");
            verify(changed>95 && maxCut>12,"Corrie not clearly sculpted");
            verify(waterMismatch==0 && wetChanged==0 && newWet==0,"Water or wet bed changed");
            verify(maxSeam<.001,"Dry modification introduced a tile seam");
            totalChanges+=changed;totalWet+=wetCount;totalSeams+=seam;
        }
        System.out.printf("PASS %s: %d modified samples, %d existing wet controls, %d seam comparisons%n",quality,totalChanges,totalWet,totalSeams);
    }
    private static boolean openToBorder(double[] h,int width,double allowance) {
        int mid=(width/2)*width+width/2;
        double max=h[mid]+allowance;
        boolean[] seen=new boolean[h.length];
        ArrayDeque<Integer> pending=new ArrayDeque<>();
        pending.add(mid); seen[mid]=true;
        while(!pending.isEmpty()) {
            int i=pending.remove();
            int x=i%width,z=i/width;
            if(x==0 || x==width-1 || z==0 || z==width-1)return true;
            for(int j:new int[]{i-1,i+1,i-width,i+width}) {
                if(!seen[j] && h[j]<=max) { seen[j]=true; pending.add(j); }
            }
        }
        return false;
    }
    private static void verify(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
    }
}
