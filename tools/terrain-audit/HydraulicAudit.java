package dev.terraalpina.terrain;
import java.util.*;
public class HydraulicAudit {
 static int n,wet,high,states,stages,heights,channels,lips,lipFailure,oldBlockWet,newBlockWet;
 static TerrainGenerator old,now;
 static double maxFormulaError;
 static void sample(int x,int z){
  var a=old.regionAt(x,z);var b=now.regionAt(x,z);
  double h=a.heightAt(x,z),k=b.heightAt(x,z);int w=a.waterAt(x,z),v=b.waterAt(x,z);
  double exp=AlpineReliefProfile.ground(h,w);
  maxFormulaError=Math.max(maxFormulaError,Math.abs(exp-k));
  if(Math.abs(exp-k)>1e-8)heights++;
  if(v!=AlpineReliefProfile.stage(w))stages++;
  boolean oldWet=w>Math.floor(h),newWet=v>Math.floor(k);
  if(oldWet!=newWet || (w>h)!=(v>k))states++;
  if(oldWet)oldBlockWet++;if(newWet)newBlockWet++;
  if(w>0)wet++;if(w>135)high++;
  if(a.headwaterChannelAt(x,z)!=b.headwaterChannelAt(x,z))channels++;
  boolean lip=a.headwaterLipAt(x,z),lip2=b.headwaterLipAt(x,z);
  if(lip!=lip2)channels++;
  if(lip){
    lips++;
    boolean flows=false;
    for(int dir=0;dir<4;dir++){
      int xx=x+(dir==0?1:dir==1?-1:0),zz=z+(dir==2?1:dir==3?-1:0);
      var adj=now.regionAt(xx,zz);int nw=adj.waterAt(xx,zz);
      if(nw>Math.floor(adj.heightAt(xx,zz))&&v>nw)flows=true;
    }
    if(!flows||!newWet)lipFailure++;
  }
  n++;
 }
 static void window(int cx,int cz,int r,int stride){
   for(int z=cz-r;z<=cz+r;z+=stride)for(int x=cx-r;x<=cx+r;x+=stride)sample(x,z);
 }
 static void path(int cx,int cz){
  Set<Long> seen=new HashSet<>();int cell=RiverNetwork.HEADWATER_CELL;
  for(int z=Math.floorDiv(cz-1600,cell);z<=Math.floorDiv(cz+1600,cell);z++)
   for(int x=Math.floorDiv(cx-1600,cell);x<=Math.floorDiv(cx+1600,cell);x++){
    var path=old.headwaters().inspect(x,z);
    if(path==null||path.columns().isEmpty())continue;
    for(long k:path.columns().keySet()){
      int wx=(int)(k>>32),wz=(int)k;
      if(Math.abs(wx-cx)>1050||Math.abs(wz-cz)>1050||!seen.add(k))continue;
      sample(wx,wz);
    }
   }
  System.out.printf("inherited full path columns around (%d,%d): %d%n",cx,cz,seen.size());
 }
 public static void main(String[] args){
  long seed=Long.parseLong(args[0]);var q=WorldgenConfig.Quality.valueOf(args[1]);
  old=new TerrainGenerator(seed,new WorldgenConfig(q,196,22));now=new TerrainGenerator(seed,new WorldgenConfig(q,196,23));
  if(seed==1){window(560,-1024,112,1);window(-688,-400,96,2);path(-1700,-1200);}
  if(seed==12345){window(396,-2879,64,1);window(4056,-3376,120,1);path(396,-2879);}
  if(seed==6437427750436655120L){window(373,-3824,96,1);window(613,-3472,96,2);path(613,-3472);}
  System.out.printf(Locale.ROOT,"seed%d %s exact columns %d wet-stage support %d high-water %d old/new block-wet %d/%d stageMismatch %d stateMismatch %d heightFormulaMismatch %d maxError %.9f headwater/lip mismatches %d lips checked %d failed downstream %d%n",seed,q,n,wet,high,oldBlockWet,newBlockWet,stages,states,heights,maxFormulaError,channels,lips,lipFailure);
  if(stages+states+heights+channels+lipFailure!=0)throw new AssertionError("mapped hydrology regression");
 }
}
