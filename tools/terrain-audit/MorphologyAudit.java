package dev.terraalpina.terrain;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.*;
/** Same-area island shapes and real routed rivers. Finite, non-exhaustive windows. */
public class MorphologyAudit {
    public static void main(String[] args)throws Exception {
        Locale.setDefault(Locale.ROOT);
        long seed=2026;var gen=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,32,17));
        int n=129,step=12,mid=n/2;boolean[] land=new boolean[n*n];double[] heights=new double[n*n];
        BufferedImage map=new BufferedImage(n,n,BufferedImage.TYPE_INT_RGB);
        for(int j=0;j<n;j++)for(int i=0;i<n;i++){
            int x=-8704+(i-mid)*step,z=-7680+(j-mid)*step;var r=gen.regionAt(x,z);int k=j*n+i;
            heights[k]=r.heightAt(x,z);land[k]=r.waterAt(x,z)<=heights[k];
            int shade=(int)Math.clamp(136+(heights[k]-64)*2,55,240);
            map.setRGB(i,j,land[k]?(shade<<16|shade<<8|shade/2):0x306686);
        }
        // 4-neighbour flood fill; exclude everything touching the edge. Pixel perimeter is NOT coastline length.
        boolean[] seen=new boolean[n*n];int[] q=new int[n*n];int groups=0,nland=0,large=0;double maxFill=0;
        for(int start=0;start<n*n;start++)if(!seen[start]&&land[start]){
            int k=0,e=1,minx=n,minz=n,maxx=0,maxz=0;q[0]=start;seen[start]=true;
            while(k<e){int v=q[k++],x=v%n,z=v/n;minx=Math.min(minx,x);maxx=Math.max(maxx,x);minz=Math.min(minz,z);maxz=Math.max(maxz,z);
                int[] next={x==0?-1:v-1,x==n-1?-1:v+1,z==0?-1:v-n,z==n-1?-1:v+n};
                for(int w:next)if(w>=0&&land[w]&&!seen[w]){q[e++]=w;seen[w]=true;}
            }
            nland+=e;
            if(minx>0&&minz>0&&maxx<n-1&&maxz<n-1&&e>=4){
                groups++;large=Math.max(large,e);double fill=e/(double)((maxx-minx+1)*(maxz-minz+1));maxFill=Math.max(maxFill,fill);
            }
        }
        System.out.printf("shelf actual: seed 2026 center -8704,-7680; dry %.1f%%; enclosed land patches >=4 cells %d; largest enclosed %d cells; max bounding-box fill %.3f%n",100.*nland/(n*n),groups,large,maxFill);
        if(args.length>0){Path p=Files.createDirectories(Path.of(args[0]));ImageIO.write(map,"png",p.resolve("shelf-islands.png").toFile());}
        int total=0;List<Double> sinuosity=new ArrayList<>(),angle=new ArrayList<>();
        for(long s:new long[]{77777,12345,2026}){
            var paths=RiverNetwork.forSeed(s).collectRiversInRange(7500);
            for(var p:paths){double[] xx=p.xs(),zz=p.zs();int end=xx.length-1;if(end<2)continue;
                double length=0;for(int a=1;a<=end;a++){double dx=xx[a]-xx[a-1],dz=zz[a]-zz[a-1];double dl=Math.hypot(dx,dz);length+=dl;
                    if(a>1){double ax=xx[a-1]-xx[a-2],az=zz[a-1]-zz[a-2];double al=Math.hypot(ax,az);if(dl*al>1e-8)angle.add(Math.toDegrees(Math.acos(Math.clamp((dx*ax+dz*az)/(dl*al),-1,1))));}
                }
                double endToEnd=Math.hypot(xx[end]-xx[0],zz[end]-zz[0]);if(endToEnd>0)sinuosity.add(length/endToEnd);total++;
            }
        }
        try {
            var enumerate=RiverNetwork.class.getDeclaredMethod("collectDistributariesInRange",int.class);
            enumerate.setAccessible(true);int arms=0,tested=0;
            for(long s:new long[]{77777,12345,2026}){
                var routed=RiverNetwork.forSeed(s);var terrain=new TerrainGenerator(s,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,16,17));
                @SuppressWarnings("unchecked") var branches=(List<RiverNetwork.RiverPath>)enumerate.invoke(routed,7500);
                arms+=branches.size();
                if(!branches.isEmpty()){
                    var b=branches.get(0);int end=b.xs().length-1;
                    int x=(int)Math.round(b.xs()[end]),z=(int)Math.round(b.zs()[end]);
                    var r=terrain.regionAt(x,z);if(r.waterAt(x,z)>r.heightAt(x,z))tested++;
                    System.out.printf("branch %d endpoint %d,%d: height %.2f water %d, marine mask %.3f%n",s,x,z,r.heightAt(x,z),r.waterAt(x,z),BiomeClimate.oceanWeight(s,x,z));
                }
            }
            System.out.printf("real traced distributary paths inside windows %d, wet representative exits %d%n",arms,tested);
        } catch(NoSuchMethodException oldBaseline) {System.out.println("Baseline has no distributary routing.");}
        if(total>0)System.out.printf("rivers in В±7500 x 3 seeds: n=%d median sinuosity %.3f p95 bend %.2f degrees max %.2f%n",total,NaturalTerrainAudit.quant(sinuosity,.5),NaturalTerrainAudit.quant(angle,.95),NaturalTerrainAudit.quant(angle,1));
        else System.out.println("WARNING: no rivers in test windows");
    }
}
