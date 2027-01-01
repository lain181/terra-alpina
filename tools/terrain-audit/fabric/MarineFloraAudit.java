package dev.terraalpina.minecraft;

import dev.terraalpina.terrain.*;
import java.util.*;
import java.lang.reflect.Proxy;
import java.util.function.IntFunction;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Real registry and production pre-decoration bed; a chunk-local placement
 * fixture, not a claim that vanilla decorators left those exact columns open. */
public final class MarineFloraAudit {
    private static WorldGenLevel fixture(IntFunction<BlockState> pre,int blockedY,Map<Integer,BlockState> writes) {
        return (WorldGenLevel) Proxy.newProxyInstance(MarineFloraAudit.class.getClassLoader(),
            new Class<?>[]{WorldGenLevel.class},(a,m,args)-> {
                int y=args==null||args.length==0||!(args[0] instanceof BlockPos b)?0:b.getY();
                return switch(m.getName()) {
                    case "getBlockState"->writes.getOrDefault(y,pre.apply(y));
                    case "getFluidState"->writes.getOrDefault(y,pre.apply(y)).getFluidState();
                    case "ensureCanWrite"->true;
                    case "setBlock"-> {
                        if(y==blockedY && !((BlockState)args[1]).is(Blocks.WATER))yield false;
                        writes.put(y,(BlockState)args[1]);yield true;
                    }
                    default->throw new UnsupportedOperationException(m.toString());
                };
            });
    }
    private static void guardTests() {
        var writes=new HashMap<Integer,BlockState>();
        var rock=Blocks.TUFF.defaultBlockState();var water=Blocks.WATER.defaultBlockState();
        var flowing=water.setValue(LiquidBlock.LEVEL,3);var seaGrass=Blocks.SEAGRASS.defaultBlockState();
        int n=MarineFlora.plant(fixture(y->y==48?rock:water,0,writes),16,48,16,5);
        if(n!=5||writes.size()!=5||!writes.get(53).is(Blocks.KELP)
            ||writes.get(53).getValue(GrowingPlantHeadBlock.AGE)!=GrowingPlantHeadBlock.MAX_AGE)
            throw new AssertionError("Natural source water fixture did not produce kelp");
        for(var e:writes.entrySet())if(!e.getValue().getFluidState().isSourceOfType(Fluids.WATER))
            throw new AssertionError("Kelp removed water");
        for(var obstacle:List.of(flowing,seaGrass,Blocks.KELP.defaultBlockState(),Blocks.AIR.defaultBlockState())) {
            writes.clear();
            n=MarineFlora.plant(fixture(y->y==48?rock:y==49?obstacle:water,0,writes),16,48,16,5);
            if(n!=0||!writes.isEmpty())throw new AssertionError("Obstructed state was overwritten: "+obstacle);
        }
        writes.clear();
        n=MarineFlora.plant(fixture(y->y==48?Blocks.CLAY.defaultBlockState():water,0,writes),16,48,16,5);
        if(n!=0||!writes.isEmpty())throw new AssertionError("Soft mud substrate planted");
        writes.clear();
        n=MarineFlora.plant(fixture(y->y==48?rock:water,51,writes),16,48,16,5);
        if(n!=0||writes.values().stream().anyMatch(a->!a.is(Blocks.WATER)))
            throw new AssertionError("Rejected footprint left a partial stem");
        System.out.println("Kelp guard tests PASS: solid natural substrate, preserved water fluid, mature tip, source/plant/depth/rejection protection");
    }
    private static AlpinaBiomeSource biome(long seed,int generation) throws Exception {
        var bc=AlpinaBiomeSource.class.getDeclaredConstructors()[0];bc.setAccessible(true);
        var bs=(AlpinaBiomeSource)bc.newInstance(WorldgenConfig.Quality.STANDARD,56,generation,
            null,null,null,null,null,null,null,null,Optional.empty(),Optional.empty(),Optional.empty(),Optional.empty());
        bs.bind(seed);return bs;
    }
    private static void candidates(long seed,int cx,int cz,int extent,boolean wantKelp) throws Exception {
        var bs=biome(seed,18);var gc=AlpinaChunkGenerator.class.getDeclaredConstructors()[0];gc.setAccessible(true);
        var g=(AlpinaChunkGenerator)gc.newInstance(bs,CaveMode.ALPINA);var t=bs.world().terrain();
        var accessor=LevelHeightAccessor.create(-64,768);
        int accepted=0,stems=0,best=0,bx=0,bz=0,by=0,top=0;boolean inspect=wantKelp;
        var chunks=new LinkedHashMap<Long,Integer>();
        for(int j=Math.floorDiv(cz-extent,2);j<=Math.floorDiv(cz+extent,2);j++)
            for(int i=Math.floorDiv(cx-extent,2);i<=Math.floorDiv(cx+extent,2);i++) {
                long hash=MarineFlora.cellHash(seed,i,j);int x=i*2+(int)(hash&1),z=j*2+(int)((hash>>>19)&1);
                var r=t.regionAt(x,z);int len=MarineFlora.candidateLength(r,seed,x,z,hash);
                if(len<=0)continue;
                accepted++;
                if(!inspect)continue;
                int y=SurfaceGenerator.rockTop(r,x,z);
                var col=g.getBaseColumn(x,z,accessor,null);
                var writes=new HashMap<Integer,BlockState>();
                int n=MarineFlora.plant(fixture(col::getBlock,0,writes),x,y,z,len);
                if(n>0) {
                    stems++;
                    long k=((long)Math.floorDiv(x,16)<<32)|(Math.floorDiv(z,16)&0xffffffffL);
                    chunks.merge(k,1,Integer::sum);
                }
                if(n>best){best=n;bx=x;bz=z;by=y;top=y+n;}
            }
        System.out.printf("seed=%d (%d,%d) extent=%d kelp candidates=%d stems=%d tallest=%d at (%d,%d,%d)..Y%d%n",
            seed,cx,cz,extent,accepted,stems,best,bx,by,bz,top);
        chunks.entrySet().stream().sorted(Map.Entry.<Long,Integer>comparingByValue().reversed()).limit(5).forEach(e->
            System.out.printf(" chunk=(%d,%d) force=%d,%d stems=%d%n",e.getKey()>>32,e.getKey().intValue(),
               (e.getKey()>>32)*16+8,e.getKey().intValue()*16+8,e.getValue()));
        if(wantKelp&&stems<4||!wantKelp&&accepted!=0)throw new AssertionError("Unexpected patch or control");
    }
    public static void main(String[] args)throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        guardTests();
        if(args.length>0){
            candidates(Long.parseLong(args[0]),Integer.parseInt(args[1]),Integer.parseInt(args[2]),
                Integer.parseInt(args[3]),Boolean.parseBoolean(args[4]));
        }
    }
}
