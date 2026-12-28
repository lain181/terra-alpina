package dev.terraalpina.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Actual Fabric terrain columns. Set region width/spacing as in STANDARD or HIGH. */
public final class FloodplainMosaicAudit {
    record Site(int x,int z,int radius,int spacing,boolean control){}
    record Column(int x,int z,double h,int water,boolean control){}
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}

    private static List<Column> capture(TerrainGenerator t,Site... sites) {
        List<Column> r=new ArrayList<>();
        for (Site s:sites)for(int z=s.z-s.radius;z<=s.z+s.radius;z+=s.spacing)
            for(int x=s.x-s.radius;x<=s.x+s.radius;x+=s.spacing) {
                var map=t.regionAt(x,z);
                r.add(new Column(x,z,map.heightAt(x,z),map.waterAt(x,z),s.control));
            }
        return r;
    }

    private static int checkSeam(TerrainGenerator t,int seam,int middle,boolean xAxis) {
        int checks=0;
        for(int p=middle-96;p<=middle+96;p+=1) {
            int x=xAxis?seam:p,z=xAxis?p:seam;
            var a=t.regionAt(x-(xAxis?1:0),z-(xAxis?0:1));var b=t.regionAt(x,z);
            require(a.heightAt(x,z)==b.heightAt(x,z) && a.waterAt(x,z)==b.waterAt(x,z),
              "seam changes coordinate "+x+","+z);
            checks++;
        }
        return checks;
    }

    public static void main(String[] args) {
        long seed=args.length>0?Long.parseLong(args[0]):12345;
        var quality=args.length>1?WorldgenConfig.Quality.valueOf(args[1]):WorldgenConfig.Quality.STANDARD;
        Site[] sites=switch((int)seed) {
            case 12345 -> new Site[]{new Site(6277,-6509,176,2,false),new Site(2640,-3904,192,2,false)};
            case 77777 -> new Site[]{new Site(6903,-5681,128,2,false),new Site(5090,1986,264,2,true),
                new Site(5718,2860,120,4,true)};
            case 2026 -> new Site[]{new Site(4450,-3284,144,2,false),new Site(-9302,-9382,136,2,true),
                new Site(9757,512,136,4,true)};
            default -> throw new IllegalArgumentException("Unknown A/B fixture seed "+seed);
        };
        // Construct and sample each generator in order; the network caches per seed.
        var old=capture(new TerrainGenerator(seed,new WorldgenConfig(quality,56,17)),sites);
        var terrain=new TerrainGenerator(seed,new WorldgenConfig(quality,56,18));
        var updated=capture(terrain,sites);
        int changed=0,wet=0,control=0,oneBlock=0;
        double max=0,detailLift=0;
        int maxX=0,maxZ=0;
        for(int i=0;i<old.size();i++) {
            var a=old.get(i);var b=updated.get(i);double delta=a.h-b.h;
            boolean flooded=a.water>a.h;
            if(flooded)wet++;
            if(a.control)control++;
            require(a.water==b.water && flooded==(b.water>b.h),"water change at "+a.x+","+a.z);
            if(a.control || flooded)require(delta==0,"protected bed/land change at "+a.x+","+a.z);
            if(Math.abs(delta)>1e-6) {
                // The input grid only lowers, but normal per-column smoothing/rock
                // detail can respond slightly differently to the lowered neighbor.
                detailLift=Math.max(detailLift,-delta);
                require(b.water==0 && b.h>=68 && delta>-.45 && delta<5,"unsafe dry scrolled bed "+a+" to "+b+" delta="+delta);
                changed++;
                if(delta>=1)oneBlock++;
                if(delta>max){max=delta;maxX=a.x;maxZ=a.z;}
            }
        }
        int seam=seed==12345?checkSeam(terrain,2560,-3904,true)+checkSeam(terrain,-4096,2640,false)
            +checkSeam(terrain,6144,-6509,true):seed==77777?checkSeam(terrain,5120,1986,true):checkSeam(terrain,-9216,-9382,true);
        require(wet>0,"fixture must include real water");
        if(seed==12345 && quality!=WorldgenConfig.Quality.FAST)require(changed>80&&oneBlock>8&&max>=1.15,"missing visible floodplain relief");
        System.out.printf(Locale.ROOT,"seed=%d %s %d columns: %d touched, %d ≥1 block; max %.3f @ (%d,%d), %d wet beds and %d protected control columns identical; %d seam pairs equal; max indirect uplift %.6f%n",
            seed,quality,old.size(),changed,oneBlock,max,maxX,maxZ,wet,control,seam,detailLift);
    }
}
