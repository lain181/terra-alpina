package dev.terraalpina.minecraft.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Hand-shaped, compact crowns. Static immutable geometry, no world/chunk lookups or per-seed caches. */
final class SilvaShape {
    private static final int MARK = 1 << 22;
    enum Form {
        RIDGE_PINE(2), OPEN_PINE(2), CROWNED_PINE(2), VILLAGE_PINE(2),
        BIRCH(2), BENT_BIRCH(2), ASPEN(2), POPLAR(3), LARCH(2), GOLD_LARCH(3), OAK(2), MAPLE(2);
        final int cap;
        Form(int cap){this.cap=cap;}
    }
    record Profile(int h,int crownStart,int stemTop,int pattern,int symmetry,boolean solidFoot) {
        int token(int y){
            if(y<crownStart||y>stemTop)throw new IllegalArgumentException("Outside supported crown");
            int last=lastLayer(pattern);
            int raw=Math.min(last-1,Math.round(last*(float)(y-crownStart)/(h-1-crownStart)));
            int cap=y==stemTop?h-1-stemTop:0;
            return MARK|pattern|(raw<<6)|(symmetry<<12)|(cap<<15)|(y==crownStart?Math.min(2,crownStart-1)<<18:0);
        }
    }
    static Profile profile(Form f,int height,long seed){
        var rng=new SplittableRandom(seed);
        int h=Math.clamp(height,7,48);
        // Like the accepted spruces, keep a continuous low canopy. Mature wild trees
        // may show real broad bark at the foot; slender individuals retain narrow posts.
        // Choose independently of the leaf pattern, so each canopy can display either foot.
        int start=h<14?1:1+rng.nextInt(2);
        int pattern=f.ordinal()*3+rng.nextInt(3), symmetry=rng.nextInt(8);
        int barkInTwelve=switch(f){
            case OAK,MAPLE -> 10;
            case OPEN_PINE,CROWNED_PINE,BIRCH,BENT_BIRCH,ASPEN -> 8;
            case RIDGE_PINE,LARCH,GOLD_LARCH -> 7;
            case VILLAGE_PINE,POPLAR -> 6;
        };
        boolean bark=rng.nextInt(12) < barkInTwelve-(h<=12?2:0);
        // Keep the accepted mantle; only tall barked trees occasionally expose a third
        // grounded log for a readable mature silhouette. No lateral wood ever appears.
        if(bark && h>=13)start=Math.max(2,start);
        if(bark && h>=17 && rng.nextInt(3)==0)start=3;
        return new Profile(h,start,h-1-f.cap,pattern,symmetry,bark);
    }
    static boolean matches(int n){return (n&MARK)!=0;}
    private static int lastLayer(int p){return SilvaTemplates.ROWS[p].length/16-1;}
    // Lazily initialized, bounded solely by packaged data. All eight rotations are baked
    // at first access; readers never share mutable world state.
    private static final class Table {
        static final List<List<List<List<WoodlandShape.Point>>>> DATA=build();
        private static List<List<List<List<WoodlandShape.Point>>>> build(){
            var out=new ArrayList<List<List<List<WoodlandShape.Point>>>>();
            for(byte[] b:SilvaTemplates.ROWS){
                var rot=new ArrayList<List<List<WoodlandShape.Point>>>();
                for(int s=0;s<8;s++){
                    var lay=new ArrayList<List<WoodlandShape.Point>>();
                    for(int i=0;i<b.length/16;i++){
                        var row=new ArrayList<WoodlandShape.Point>();
                        for(int z=-5;z<=5;z++)for(int x=-5;x<=5;x++){
                            int n=(z+5)*11+x+5;
                            if((x==0&&z==0)||((b[16*i+(n>>>3)]>>>(n&7))&1)==0)continue;
                            int u=(s&4)==0?x:-x;
                            int rx=switch(s&3){case 1->-z;case 2->-u;case 3->z;default->u;};
                            int rz=switch(s&3){case 1->u;case 2->-z;case 3->-u;default->z;};
                            row.add(new WoodlandShape.Point(rx,0,rz));
                        }
                        lay.add(List.copyOf(row));
                    }
                    rot.add(List.copyOf(lay));
                }
                out.add(List.copyOf(rot));
            }
            return List.copyOf(out);
        }
    }
    static List<WoodlandShape.Point> slice(int tag){
        int p=tag&63, raw=(tag>>>6)&63, sym=(tag>>>12)&7, cap=(tag>>>15)&3;
        var rows=Table.DATA.get(p).get(sym);
        int skirt=(tag>>>18)&3;
        boolean pendant = skirt!=0 && (p/3==Form.BIRCH.ordinal() || p/3==Form.BENT_BIRCH.ordinal());
        if(cap==0 && !pendant)return rows.get(raw);
        var r=new ArrayList<>(rows.get(raw));
        if(pendant) {
            // Weeping birch: a few leaf-only streamers below the shoulder. Never fill in
            // an entire disc or attach wood to their ends. All tips are within 6 of this real log.
            int kept=0;
            for(var pt:rows.get(raw)){
                int m=Math.abs(pt.x())+Math.abs(pt.z());
                if(m<2||m>4||Math.floorMod(pt.x()*11+pt.z()*7+p,3)!=0)continue;
                r.add(new WoodlandShape.Point(pt.x(),-1,pt.z()));
                if(kept++==0 && skirt>=2)r.add(new WoodlandShape.Point(pt.x(),-2,pt.z()));
                if(kept==3)break;
            }
        }
        if(cap==0)return r;
        int end=rows.size()-1;
        for(int dy=1;dy<=cap;dy++){
            int layer=raw+Math.round((end-raw)*(float)dy/cap);
            r.add(new WoodlandShape.Point(0,dy,0));
            for(var pt:rows.get(layer))
                if(Math.abs(pt.x())+Math.abs(pt.z())+dy<=6)
                    r.add(new WoodlandShape.Point(pt.x(),dy,pt.z()));
        }
        return r;
    }
    private SilvaShape(){}
}
