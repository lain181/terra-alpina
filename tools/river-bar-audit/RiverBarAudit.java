package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayList;
import java.util.Locale;

/** Paired inner/outer banks sampled normal to the same actual routed station; preserved straight
 * and outer shores are controls. Both passes resolve the real pre-decoration MC block. */
public final class RiverBarAudit {
    static BlockState top(RegionMap r, ClimateEngine c,long seed,int x,int z,int y,int water,double sw,double vw) {
        boolean scot=sw>.001||vw>.001;
        var s=scot?ScottishSurface.skin(r,c,seed,x,z,y,water,sw,vw):SurfaceGenerator.skin(r,c,seed,x,z,y,water);
        int d=SurfaceGenerator.bedrockDepth(seed,x,z);
        int strata=c.layered()?SurfaceGenerator.strataAt(r,c,seed,x,z,y,s):SurfaceGenerator.NO_STRATA;
        return scot?ScottishSurface.ground(s,0,y,y,seed,x,z,d,-64,strata,sw,vw):SurfaceGenerator.ground(s,0,y,d,-64,strata);
    }
    static String id(BlockState b){return BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString();}
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        int bends=0,straight=0,good=0,changed=0,right=0,left=0,outer=0,sc=0,unchangedOuter=0,unchangedStraight=0,wet=0,exposed=0,upperSand=0,lowerGravel=0,outerEligible=0,straightEligible=0;
        for(String arg:args){
            long seed=Long.parseLong(arg);var terrain=new TerrainGenerator(seed,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,56,17));
            var climate=new ClimateEngine(seed,6);var rn=RiverNetwork.forSeed(seed);int sb=0,ss=0,sGood=0;
            var stations=new ArrayList<int[]>();double[] v=new double[10],p=new double[10];
            for(var trunk:rn.collectRiversInRange(8500)){
                double[] xs=trunk.xs(),zs=trunk.zs();
                for(int i=4;i<xs.length-4;i+=2){
                    int cx=(int)Math.round(xs[i]),cz=(int)Math.round(zs[i]);
                    if(Math.abs(cx)>9000||Math.abs(cz)>9000)continue;
                    rn.sample(cx,cz,v); boolean bend=Math.abs(v[6])>.5;
                    if((bend?sb>=20:ss>=8) || (!bend&&Math.abs(v[6])>.09) || v[7]<.44||v[4]<.14||v[4]>.70||v[2]>.01)continue;
                    boolean near=false;for(var a:stations)if(Math.hypot(a[0]-cx,a[1]-cz)<180){near=true;break;}if(near)continue;
                    stations.add(new int[]{cx,cz}); if(bend){sb++;bends++;}else{ss++;straight++;}
                    double dx=xs[i+2]-xs[i-2],dz=zs[i+2]-zs[i-2],l=Math.hypot(dx,dz);
                    int n=0,savedX=0,savedZ=0,ctlX=0,ctlZ=0,controlCount=0;String old="",now="";
                    for(int sign:new int[]{-1,1})for(double q=.46;q<1.70;q+=.055){
                        int x=(int)Math.round(cx-sign*dz/l*v[1]*q),z=(int)Math.round(cz+sign*dx/l*v[1]*q);
                        var r=terrain.regionAt(x,z);int y=SurfaceGenerator.rockTop(r,x,z),w=r.waterAt(x,z);
                        double sw=r.scottishWeightAt(x,z),vw=r.volcanicWeightAt(x,z);
                        var a=top(r,climate,seed,x,z,y,w,sw,vw);
                        var b=RiverBarMaterials.skin(r,climate,seed,x,z,y,w,sw,vw,a);
                        rn.sample(x,z,p);boolean inner=p[6]*p[8]>0,actualStraight=Math.abs(p[6])<.20;
                        if(!inner && !actualStraight && y>=w-2&&y<=w+2&&Math.abs(q-1)<.25){ctlX=x;ctlZ=z;controlCount++;}
                        if(!inner&&!actualStraight)unchangedOuter++;if(actualStraight)unchangedStraight++;
                        if(w>=64 && y>=w-2 && y<=w+2){if(!inner && !actualStraight)outerEligible++;if(actualStraight)straightEligible++;}
                        if(a!=b){
                            if(y>=w)exposed++;else wet++; if(id(b).equals("minecraft:sand"))upperSand++;else lowerGravel++;
                            if(b!=RiverBarMaterials.skin(r,climate,seed,x,z,y,w,sw,vw,a))throw new AssertionError("Not deterministic");
                            if(!inner)outer++;if(actualStraight)sc++;
                            if(n==0||y>=w&&old.endsWith("gravel")){savedX=x;savedZ=z;old=id(a);now=id(b);}
                            n++;changed++;
                        }
                    }
                    if(n>0&&bend){sGood++;good++; if(v[6]>0)left++;else right++;
                       System.out.printf("PAIR seed=%d center=%d,%d inside=%d,%d %s>%s outer=%d,%d controlSamples=%d n=%d%n",seed,cx,cz,savedX,savedZ,old,now,ctlX,ctlZ,controlCount,n);}
                }
                if(sb>=20&&ss>=8)break;
            }
            System.out.printf("SEED %d bends=%d straight=%d withMod=%d%n",seed,sb,ss,sGood);
        }
        System.out.printf("TOTAL bends=%d straight=%d qualifyingWithChange=%d changedSamples=%d turningLeft=%d turningRight=%d opposite=%d/%d straight=%d/%d%n",bends,straight,good,changed,left,right,outer,unchangedOuter,sc,unchangedStraight);
        System.out.printf("SKIN exposedOrAtWaterline=%d submerged=%d sand=%d gravel=%d nearStageOpposite=%d nearStageStraight=%d%n",exposed,wet,upperSand,lowerGravel,outerEligible,straightEligible);
        if(outer!=0||sc!=0||unchangedOuter<100||unchangedStraight<100||left<2||right<2||good<7)throw new AssertionError("Unexpected sides/coverage");
    }
}
