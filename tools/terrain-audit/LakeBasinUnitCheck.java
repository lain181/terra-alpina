package dev.terraalpina.terrain;
import java.util.Arrays;
public final class LakeBasinUnitCheck {
 static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static float bed(GlacialLakes.Lake l,int x,int z){int gx=(x-l.x())/l.spacing(),gz=(z-l.z())/l.spacing();if(gx<0||gz<0||gx>=l.width()||gz>=l.rows())return Float.NaN;return l.bed()[gz*l.width()+gx];}
 static float rim(GlacialLakes.Lake l,int x,int z){int gx=(x-l.x())/l.spacing(),gz=(z-l.z())/l.spacing();if(gx<0||gz<0||gx>=l.width()||gz>=l.rows())return Float.NaN;return l.rim()[gz*l.width()+gx];}
 public static void main(String[] args){
  int side=41,g=8,center=20,level=100,n=side*side;float[] ground=new float[n],carved=new float[n];boolean[] wet=new boolean[n];int[] work=new int[n];
  Arrays.fill(ground,108);Arrays.fill(carved,108);
  for(int z=10;z<=30;z++)for(int x=10;x<=30;x++){
    int i=z*side+x;wet[i]=true;ground[i]=98;carved[i]=70;
  }
  carved[center*side+center]=30;
  // Diagonal only satellite (an 8-connected flood considers this the same lake).
  int sat=31*side+31;wet[sat]=true;ground[sat]=99;carved[sat]=94;
  // The measured lowest dry sill is at the accepted level, not below.
  int spill=20*side+31;ground[spill]=100;carved[spill]=100;
  // Rocky slope on right, broad flat bank on left.
  for(int z=10;z<=30;z++)for(int x=32;x<side-1;x++){ground[z*side+x]=100+(x-31)*5;carved[z*side+x]=ground[z*side+x];}
  var l=BasinLakeMargins.trim(8080,0,0,g,side,(short)level,ground,carved,work,wet);
  int count=0;for(float y:l.bed())if(!Float.isNaN(y))count++;
  require(count==441,"Cardinally isolated water should not become a separate pool");
  require(Float.isNaN(bed(l,31*g,31*g)),"Satellite incorrectly wet");
  require(Float.isNaN(bed(l,31*g,20*g))&&(int)Math.floor(rim(l,31*g,20*g))==100,"Dry spill saddle was opened");
  require(l.level()==100,"Accepted lake water level changed");
  require(bed(l,20*g,20*g)==30,"Deep glacial basin altered");
  require(bed(l,10*g,20*g)>95&&bed(l,30*g,20*g)>95,"Shore should become gradual");
  System.out.printf("BasinLakeMargins: %d connected wet nodes; dry sill %.2f; preserved deepest level %.2f; shelves flat/rock %.2f/%.2f%n",count,rim(l,31*g,20*g),bed(l,20*g,20*g),bed(l,10*g,20*g),bed(l,30*g,20*g));
 }
}
