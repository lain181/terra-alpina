package dev.terraalpina.terrain;

import java.util.Arrays;

/**
 * Lake shelves are fitted to the basin that actually passed the existing
 * flood/overflow tests. No post-flood shoreline noise may invent another wet
 * component or move the spill elevation. The water mask's largest cardinally
 * connected component is the one real lake; diagonal-only remnants are not
 * promoted to water columns in Minecraft.
 */
final class BasinLakeMargins {
   private BasinLakeMargins() {}
   static final int[] DX={1,-1,0,0},DZ={0,0,1,-1};

   static GlacialLakes.Lake trim(long seed,int x0,int z0,int grid,int side,short level,
                                float[] ground,float[] bed,int[] work,boolean[] flooded){
      int size=bed.length;
      // Flood uses diagonal connectivity. A lake block must have a face-connected
      // route to the rest of the water; discard diagonal-only satellite pools.
      int[] component=new int[size];
      int label=0,largest=0,best=0;
      for(int start=0;start<size;start++){
         if(!flooded[start]||component[start]!=0)continue;
         int n=1;work[0]=start;component[start]=++label;
         for(int k=0;k<n;k++){
            int i=work[k],x=i%side,z=i/side;
            for(int j=0;j<4;j++){
               int xx=x+DX[j],zz=z+DZ[j];
               if(xx<0||zz<0||xx>=side||zz>=side)continue;
               int q=zz*side+xx;
               if(flooded[q]&&component[q]==0){component[q]=label;work[n++]=q;}
            }
         }
         if(n>largest){largest=n;best=label;}
      }
      if(largest==0)return GlacialLakes.Lake.EMPTY;
      boolean[] wet=new boolean[size];
      for(int i=0;i<size;i++)wet[i]=component[i]==best;

      float[] distance=new float[size],shoreGrade=new float[size];
      int[] nearest=new int[size];Arrays.fill(distance,Float.POSITIVE_INFINITY);Arrays.fill(nearest,-1);
      // The bank is inferred from real adjacent raw relief. Both sides of the
      // same shore share a local slope signal, not a random global shore angle.
      for(int z=1;z<side-1;z++)for(int x=1;x<side-1;x++){
         int i=z*side+x;boolean boundary=false;
         for(int j=0;j<4;j++)if(wet[i]!=wet[i+DX[j]+side*DZ[j]])boundary=true;
         if(!boundary)continue;
         float gx=(ground[i+1]-ground[i-1])/(2f*grid);
         float gz=(ground[i+side]-ground[i-side])/(2f*grid);
         double steep=TerrainNoise.smooth(.055,.60,Math.hypot(gx,gz));
         shoreGrade[i]=(float)steep;
         distance[i]=grid*.5f;nearest[i]=i;
      }
      float diagonal=(float)(grid*Math.sqrt(2));
      for(int z=1;z<side-1;z++)for(int x=1;x<side-1;x++){
         int i=z*side+x;
         relax(i,i-1,grid,distance,nearest);relax(i,i-side,grid,distance,nearest);
         relax(i,i-side-1,diagonal,distance,nearest);relax(i,i-side+1,diagonal,distance,nearest);
      }
      for(int z=side-2;z>=1;z--)for(int x=side-2;x>=1;x--){
         int i=z*side+x;
         relax(i,i+1,grid,distance,nearest);relax(i,i+side,grid,distance,nearest);
         relax(i,i+side-1,diagonal,distance,nearest);relax(i,i+side+1,diagonal,distance,nearest);
      }

      float[] rim=new float[size];Arrays.fill(rim,Float.NaN);
      int count=0;
      for(int i=0;i<size;i++){
         int x=x0+(i%side)*grid,z=z0+(i/side)*grid;
         int q=nearest[i];double d=distance[i];
         double steep=q<0?0:shoreGrade[q];
         // Smooth, varying beach width from depositional shallow banks to
         // confined rock shore. Variation affects depth/grade only, never wetness.
         double texture=TerrainNoise.sample(seed+22491L,x,z,135);
         double shelf=TerrainNoise.lerp(68,29,steep)+7*texture;
         double grade=TerrainNoise.lerp(.055,.20,steep)*(1+.12*texture);
         if(wet[i]){
            if(d<shelf){
               double blend=1-TerrainNoise.smooth(grid*1.5,shelf,d);
               double targetDepth=.55+grade*d+(.0008+.0012*steep)*d*d;
               // Preserve the inherited deeper basin; grade the littoral zone,
               // including beaches up to ~75 blocks from the waterline.
               bed[i]=(float)Math.min(level-.55,TerrainNoise.lerp(bed[i],level-targetDepth,blend));
            }
            work[count++]=i;
         }else if(d<Math.min(40,shelf)&&q>=0){
            // Preserve a physically measured threshold on the dry side. The
            // pre-flood carved candidate is an upper bound on permissible cut;
            // it cannot be lowered by the cosmetic shore pass.
            double blend=1-TerrainNoise.smooth(grid*.5,Math.min(40,shelf),d);
            double target=level+.15+grade*d;
            double sill=Math.max(level+.15,bed[i]);
            double height=Math.max(sill,TerrainNoise.lerp(ground[i],target,blend));
            // An accepted low sill is evidence of the actual outlet threshold,
            // not a place to raise a dam. Retain its integer elevation.
            if(d<=grid*1.25&&bed[i]>=level&&bed[i]<level+1.0)
               height=Math.max(level+.15,bed[i]);
            // No raised dike across an inherited low pocket; only the immediate
            // bank needs a seal against max-of-four water interpolation.
            if(d<=grid*1.55)height=Math.max(level+.15,height);
            else if(ground[i]<level&&bed[i]<level)continue;
            else height=Math.min(height,Math.max(level+.15,ground[i]+1.5));
            rim[i]=(float)Math.max(level+.15,height);
         }
      }
      return GlacialLakes.Lake.trim(x0,z0,grid,side,level,bed,work,count,rim,true);
   }

   private static void relax(int i,int q,float step,float[] distance,int[] nearest){
      if(nearest[q]>=0&&distance[q]+step<distance[i]){
         distance[i]=distance[q]+step;nearest[i]=nearest[q];
      }
   }
}
