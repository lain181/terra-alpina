package dev.terraalpina.terrain;
public class FallsAudit{
 public static void main(String[] args){
 var t=new TerrainGenerator(12345,new WorldgenConfig(WorldgenConfig.Quality.STANDARD,100,28));
 int[][] points={{-2050,-2752},{-2048,-2912},{-2025,-3056},{-1994,-3200},{-1800,-3370},{-1658,-3540},{-1500,-3720}};
 for(var pt:points){
 int hits=0, max=0;
 for(int x=pt[0]-48;x<=pt[0]+48;x++)for(int z=pt[1]-48;z<=pt[1]+48;z++){
 RegionMap m=t.regionAt(x,z);if(!m.headwaterLipAt(x,z))continue;
 int a=m.waterAt(x,z); hits++;
 for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)if(Math.abs(i)+Math.abs(j)==1){
 var n=t.regionAt(x+i,z+j);int b=n.waterAt(x+i,z+j);
 if(b>0&&n.heightAt(x+i,z+j)<b)max=Math.max(max,a-b);
 }
 }
 System.out.println(pt[0]+" "+pt[1]+" lips="+hits+" drop="+max);
 if(hits==0||max!=3)throw new AssertionError();
 }
 }}
