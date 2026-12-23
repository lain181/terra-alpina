package dev.terraalpina.terrain;

import java.util.Arrays;

final class ErosionEngine {
   private static final int MAX_CACHED_LEN = 300000;
   private static final ThreadLocal<ErosionEngine.Scratch> SCRATCH = ThreadLocal.withInitial(ErosionEngine.Scratch::new);

   private ErosionEngine() {
   }

   static float[] diffuse(float[] var0, int var1, int var2) {
      float[] var3 = (float[])var0.clone();

      for (int var4 = 0; var4 < var2; var4++) {
         for (int var5 = 1; var5 < var1 - 1; var5++) {
            int var6 = var5 * var1;

            for (int var7 = 1; var7 < var1 - 1; var7++) {
               int var8 = var6 + var7;
               float var9 = var0[var8 - 1] + var0[var8 + 1] + var0[var8 - var1] + var0[var8 + var1] - 4.0F * var0[var8];
               var3[var8] = var0[var8] + 0.18F * var9;
            }
         }

         float[] var10 = var0;
         var0 = var3;
         var3 = var10;
      }

      return var0;
   }

   static float[] erodeAlpine(float[] var0, int var1, int var2, int var3) {
      return erodeAlpineInternal(var0, var1, var2, var3, 0, true);
   }

   static float[] erodeAlpine(float[] var0, int var1, int var2, int var3, int var4) {
      return erodeAlpineInternal(var0, var1, var2, var3, var4, false);
   }

   private static float[] erodeAlpineInternal(float[] var0, int var1, int var2, int var3, int var4, boolean var5) {
      int var6 = var0.length;
      float[] var8 = var0;
      float[] var9;
      float[] var10;
      float[] var11;
      if (var6 <= 300000) {
         ErosionEngine.Scratch var7 = SCRATCH.get();
         var7.ensure(var6);
         var9 = var7.nextH;
         var10 = var7.ws;
         var11 = var7.nextWs;
      } else {
         var9 = new float[var6];
         var10 = new float[var6 << 1];
         var11 = new float[var6 << 1];
      }

      int var12 = -var1 - 1;
      int var13 = -var1;
      int var14 = -var1 + 1;
      int var15 = var1 - 1;
      int var16 = var1;
      int var17 = var1 + 1;
      float var18 = 1.0F / (1.0F * var2);
      float var19 = 1.0F / (1.4142135F * var2);
      float var20 = var2 / 8.0F;
      float var21 = 0.35F * (var20 < 1.35F ? var20 : 1.35F);
      float var22 = 2.3F * var20;
      float var23 = 1.05F / var18;
      float var24 = 1.05F / var19;
      float var25 = 4.5F * var20;
      float var26 = 3.0F * var20;

      for (int var27 = 0; var27 < var3; var27++) {
         int var28;
         int var29;
         if (var4 > 0) {
            int var30 = 1 + 2 * (var3 - 1 - var27);
            var28 = Math.max(1, var4 - var30);
            var29 = Math.min(var1 - 2, var1 - 1 - var4 + var30);
         } else {
            var28 = 1;
            var29 = var1 - 2;
         }

         int var85 = (var28 - 1) * var1;
         int var31 = (var29 + 2) * var1;
         System.arraycopy(var8, var85, var9, var85, var31 - var85);
         Arrays.fill(var11, var85 << 1, var31 << 1, 0.0F);

         for (int var32 = var28; var32 <= var29; var32++) {
            int var33 = var32 * var1;
            int var34 = var33 - var1;
            int var35 = var33 + var1;

            for (int var36 = var28; var36 <= var29; var36++) {
               int var37 = var33 + var36;
               float var38 = var8[var37];
               float var39 = var38 > 92.0F ? 0.18F + 0.42F * smoothF(92.0F, 340.0F, var38) : 0.0F;
               int var40 = var37 << 1;
               float var41 = var27 == 0 ? var39 : var10[var40] * 0.88F + var39;
               float var42 = var8[var34 + var36 - 1];
               float var43 = var8[var34 + var36];
               float var44 = var8[var34 + var36 + 1];
               float var45 = var8[var37 - 1];
               float var46 = var8[var37 + 1];
               float var47 = var8[var35 + var36 - 1];
               float var48 = var8[var35 + var36];
               float var49 = var8[var35 + var36 + 1];
               if (var41 <= 0.001F) {
                  float var50 = var42 < var43 ? var42 : var43;
                  float var51 = var44 < var45 ? var44 : var45;
                  float var52 = var46 < var47 ? var46 : var47;
                  float var53 = var48 < var49 ? var48 : var49;
                  float var54 = var50 < var51 ? var50 : var51;
                  float var55 = var52 < var53 ? var52 : var53;
                  float var56 = var54 < var55 ? var54 : var55;
                  if (!((var38 - var56) * var18 <= 1.05F)) {
                     float var57 = var38 - var42;
                     float var58 = var38 - var43;
                     float var59 = var38 - var44;
                     float var60 = var38 - var45;
                     float var61 = var38 - var46;
                     float var62 = var38 - var47;
                     float var63 = var38 - var48;
                     float var64 = var38 - var49;
                     float var65 = 0.0F;
                     float var66 = 0.0F;
                     if (var57 > 0.0F) {
                        float var67 = var57 * var19;
                        if (var67 > var65) {
                           var65 = var67;
                           var66 = var57;
                        }
                     }

                     if (var58 > 0.0F) {
                        float var105 = var58 * var18;
                        if (var105 > var65) {
                           var65 = var105;
                           var66 = var58;
                        }
                     }

                     if (var59 > 0.0F) {
                        float var106 = var59 * var19;
                        if (var106 > var65) {
                           var65 = var106;
                           var66 = var59;
                        }
                     }

                     if (var60 > 0.0F) {
                        float var107 = var60 * var18;
                        if (var107 > var65) {
                           var65 = var107;
                           var66 = var60;
                        }
                     }

                     if (var61 > 0.0F) {
                        float var108 = var61 * var18;
                        if (var108 > var65) {
                           var65 = var108;
                           var66 = var61;
                        }
                     }

                     if (var62 > 0.0F) {
                        float var109 = var62 * var19;
                        if (var109 > var65) {
                           var65 = var109;
                           var66 = var62;
                        }
                     }

                     if (var63 > 0.0F) {
                        float var110 = var63 * var18;
                        if (var110 > var65) {
                           var65 = var110;
                           var66 = var63;
                        }
                     }

                     if (var64 > 0.0F) {
                        float var111 = var64 * var19;
                        if (var111 > var65) {
                           var65 = var111;
                           var66 = var64;
                        }
                     }

                     if (var65 > 1.05F) {
                        float var112 = -1.0F;
                        float var68 = -1.0F;
                        float var69 = -1.0F;
                        float var70 = -1.0F;
                        float var71 = -1.0F;
                        float var72 = -1.0F;
                        float var73 = -1.0F;
                        float var74 = -1.0F;
                        float var75 = 0.0F;
                        if (var57 > 0.0F && var57 * var19 > 1.05F) {
                           var112 = var57 - var24;
                           var75 += var112;
                        }

                        if (var58 > 0.0F && var58 * var18 > 1.05F) {
                           var68 = var58 - var23;
                           var75 += var68;
                        }

                        if (var59 > 0.0F && var59 * var19 > 1.05F) {
                           var69 = var59 - var24;
                           var75 += var69;
                        }

                        if (var60 > 0.0F && var60 * var18 > 1.05F) {
                           var70 = var60 - var23;
                           var75 += var70;
                        }

                        if (var61 > 0.0F && var61 * var18 > 1.05F) {
                           var71 = var61 - var23;
                           var75 += var71;
                        }

                        if (var62 > 0.0F && var62 * var19 > 1.05F) {
                           var72 = var62 - var24;
                           var75 += var72;
                        }

                        if (var63 > 0.0F && var63 * var18 > 1.05F) {
                           var73 = var63 - var23;
                           var75 += var73;
                        }

                        if (var64 > 0.0F && var64 * var19 > 1.05F) {
                           var74 = var64 - var24;
                           var75 += var74;
                        }

                        if (var75 > 0.0F) {
                           float var76 = var66 * 0.35F;
                           float var77 = 0.13F * var75 * 0.25F;
                           float var78 = var76 < var77 ? var76 : var77;
                           var9[var37] -= var78;
                           float var79 = var78 / var75;
                           if (var112 > 0.0F) {
                              var9[var37 + var12] = var9[var37 + var12] + var112 * var79;
                           }

                           if (var68 > 0.0F) {
                              var9[var37 + var13] = var9[var37 + var13] + var68 * var79;
                           }

                           if (var69 > 0.0F) {
                              var9[var37 + var14] = var9[var37 + var14] + var69 * var79;
                           }

                           if (var70 > 0.0F) {
                              var9[var37 + -1] = var9[var37 + -1] + var70 * var79;
                           }

                           if (var71 > 0.0F) {
                              var9[var37 + 1] = var9[var37 + 1] + var71 * var79;
                           }

                           if (var72 > 0.0F) {
                              var9[var37 + var15] = var9[var37 + var15] + var72 * var79;
                           }

                           if (var73 > 0.0F) {
                              var9[var37 + var16] = var9[var37 + var16] + var73 * var79;
                           }

                           if (var74 > 0.0F) {
                              var9[var37 + var17] = var9[var37 + var17] + var74 * var79;
                           }
                        }
                     }
                  }
               } else {
                  float var88 = var38 - var42;
                  float var89 = var38 - var43;
                  float var90 = var38 - var44;
                  float var91 = var38 - var45;
                  float var92 = var38 - var46;
                  float var93 = var38 - var47;
                  float var94 = var38 - var48;
                  float var95 = var38 - var49;
                  float var96 = 0.0F;
                  float var97 = 0.0F;
                  float var98 = 0.0F;
                  float var99 = 0.0F;
                  float var100 = 0.0F;
                  float var101 = 0.0F;
                  float var102 = 0.0F;
                  float var103 = 0.0F;
                  float var104 = 0.0F;
                  float var113 = 0.0F;
                  if (var88 > 0.0F) {
                     float var114 = var88 * var19;
                     if (var114 > var96) {
                        var96 = var114;
                        var97 = var88;
                     }

                     var98 = var114 * var114 * var114;
                  }

                  if (var89 > 0.0F) {
                     float var115 = var89 * var18;
                     if (var115 > var96) {
                        var96 = var115;
                        var97 = var89;
                     }

                     var99 = var115 * var115 * var115;
                  }

                  if (var90 > 0.0F) {
                     float var116 = var90 * var19;
                     if (var116 > var96) {
                        var96 = var116;
                        var97 = var90;
                     }

                     var100 = var116 * var116 * var116;
                  }

                  if (var91 > 0.0F) {
                     float var117 = var91 * var18;
                     if (var117 > var96) {
                        var96 = var117;
                        var97 = var91;
                     }

                     var101 = var117 * var117 * var117;
                  }

                  if (var92 > 0.0F) {
                     float var118 = var92 * var18;
                     if (var118 > var96) {
                        var96 = var118;
                        var97 = var92;
                     }

                     var102 = var118 * var118 * var118;
                  }

                  if (var93 > 0.0F) {
                     float var119 = var93 * var19;
                     if (var119 > var96) {
                        var96 = var119;
                        var97 = var93;
                     }

                     var103 = var119 * var119 * var119;
                  }

                  if (var94 > 0.0F) {
                     float var120 = var94 * var18;
                     if (var120 > var96) {
                        var96 = var120;
                        var97 = var94;
                     }

                     var104 = var120 * var120 * var120;
                  }

                  if (var95 > 0.0F) {
                     float var121 = var95 * var19;
                     if (var121 > var96) {
                        var96 = var121;
                        var97 = var95;
                     }

                     var113 = var121 * var121 * var121;
                  }

                  float var122 = var98 + var99 + var100 + var101 + var102 + var103 + var104 + var113;
                  if (var122 > 0.0F) {
                     float var123 = var27 == 0 ? 0.0F : var10[var40 + 1];
                     float var125 = var96 < 2.4F ? var96 : 2.4F;
                     float var127 = var22 * (float)Math.sqrt(var41) * var125 * smoothF(88.0F, 145.0F, var38);
                     if (var123 < var127 && var38 > 90.0F) {
                        float var130 = var21 * (var127 - var123);
                        float var134 = var97 * 0.42F;
                        float var152 = var134 < var25 ? var134 : var25;
                        if (var130 > var152) {
                           var130 = var152;
                        }

                        var9[var37] -= var130;
                        var123 += var130;
                     } else if (var123 > var127) {
                        float var129 = 0.24F * (var123 - var127);
                        float var133 = var129 < var26 ? var129 : var26;
                        var9[var37] += var133;
                        var123 -= var133;
                     }

                     float var131 = 1.0F / var122;
                     if (var123 != 0.0F) {
                        if (var98 > 0.0F) {
                           float var135 = var98 * var131;
                           int var153 = var37 + var12 << 1;
                           var11[var153] += var41 * var135;
                           var11[var153 + 1] = var11[var153 + 1] + var123 * var135;
                        }

                        if (var99 > 0.0F) {
                           float var136 = var99 * var131;
                           int var154 = var37 + var13 << 1;
                           var11[var154] += var41 * var136;
                           var11[var154 + 1] = var11[var154 + 1] + var123 * var136;
                        }

                        if (var100 > 0.0F) {
                           float var137 = var100 * var131;
                           int var155 = var37 + var14 << 1;
                           var11[var155] += var41 * var137;
                           var11[var155 + 1] = var11[var155 + 1] + var123 * var137;
                        }

                        if (var101 > 0.0F) {
                           float var138 = var101 * var131;
                           int var156 = var37 + -1 << 1;
                           var11[var156] += var41 * var138;
                           var11[var156 + 1] = var11[var156 + 1] + var123 * var138;
                        }

                        if (var102 > 0.0F) {
                           float var139 = var102 * var131;
                           int var157 = var37 + 1 << 1;
                           var11[var157] += var41 * var139;
                           var11[var157 + 1] = var11[var157 + 1] + var123 * var139;
                        }

                        if (var103 > 0.0F) {
                           float var140 = var103 * var131;
                           int var158 = var37 + var15 << 1;
                           var11[var158] += var41 * var140;
                           var11[var158 + 1] = var11[var158 + 1] + var123 * var140;
                        }

                        if (var104 > 0.0F) {
                           float var141 = var104 * var131;
                           int var159 = var37 + var16 << 1;
                           var11[var159] += var41 * var141;
                           var11[var159 + 1] = var11[var159 + 1] + var123 * var141;
                        }

                        if (var113 > 0.0F) {
                           float var142 = var113 * var131;
                           int var160 = var37 + var17 << 1;
                           var11[var160] += var41 * var142;
                           var11[var160 + 1] = var11[var160 + 1] + var123 * var142;
                        }
                     } else {
                        if (var98 > 0.0F) {
                           float var143 = var98 * var131;
                           var11[var37 + var12 << 1] = var11[var37 + var12 << 1] + var41 * var143;
                        }

                        if (var99 > 0.0F) {
                           float var144 = var99 * var131;
                           var11[var37 + var13 << 1] = var11[var37 + var13 << 1] + var41 * var144;
                        }

                        if (var100 > 0.0F) {
                           float var145 = var100 * var131;
                           var11[var37 + var14 << 1] = var11[var37 + var14 << 1] + var41 * var145;
                        }

                        if (var101 > 0.0F) {
                           float var146 = var101 * var131;
                           var11[var37 + -1 << 1] = var11[var37 + -1 << 1] + var41 * var146;
                        }

                        if (var102 > 0.0F) {
                           float var147 = var102 * var131;
                           var11[var37 + 1 << 1] = var11[var37 + 1 << 1] + var41 * var147;
                        }

                        if (var103 > 0.0F) {
                           float var148 = var103 * var131;
                           var11[var37 + var15 << 1] = var11[var37 + var15 << 1] + var41 * var148;
                        }

                        if (var104 > 0.0F) {
                           float var149 = var104 * var131;
                           var11[var37 + var16 << 1] = var11[var37 + var16 << 1] + var41 * var149;
                        }

                        if (var113 > 0.0F) {
                           float var150 = var113 * var131;
                           var11[var37 + var17 << 1] = var11[var37 + var17 << 1] + var41 * var150;
                        }
                     }
                  }

                  if (var96 > 1.05F) {
                     float var124;
                     float var126;
                     float var128;
                     if (var38 <= 135.0F) {
                        var124 = 1.05F;
                        var126 = var23;
                        var128 = var24;
                     } else {
                        var124 = 1.05F + 1.05F * smoothF(135.0F, 310.0F, var38);
                        if (var96 <= var124) {
                           continue;
                        }

                        var126 = var124 / var18;
                        var128 = var124 / var19;
                     }

                     float var132 = -1.0F;
                     float var151 = -1.0F;
                     float var161 = -1.0F;
                     float var162 = -1.0F;
                     float var163 = -1.0F;
                     float var164 = -1.0F;
                     float var165 = -1.0F;
                     float var166 = -1.0F;
                     float var80 = 0.0F;
                     if (var88 > 0.0F && var88 * var19 > var124) {
                        var132 = var88 - var128;
                        var80 += var132;
                     }

                     if (var89 > 0.0F && var89 * var18 > var124) {
                        var151 = var89 - var126;
                        var80 += var151;
                     }

                     if (var90 > 0.0F && var90 * var19 > var124) {
                        var161 = var90 - var128;
                        var80 += var161;
                     }

                     if (var91 > 0.0F && var91 * var18 > var124) {
                        var162 = var91 - var126;
                        var80 += var162;
                     }

                     if (var92 > 0.0F && var92 * var18 > var124) {
                        var163 = var92 - var126;
                        var80 += var163;
                     }

                     if (var93 > 0.0F && var93 * var19 > var124) {
                        var164 = var93 - var128;
                        var80 += var164;
                     }

                     if (var94 > 0.0F && var94 * var18 > var124) {
                        var165 = var94 - var126;
                        var80 += var165;
                     }

                     if (var95 > 0.0F && var95 * var19 > var124) {
                        var166 = var95 - var128;
                        var80 += var166;
                     }

                     if (var80 > 0.0F) {
                        float var81 = var97 * 0.35F;
                        float var82 = 0.13F * var80 * 0.25F;
                        float var83 = var81 < var82 ? var81 : var82;
                        var9[var37] -= var83;
                        float var84 = var83 / var80;
                        if (var132 > 0.0F) {
                           var9[var37 + var12] = var9[var37 + var12] + var132 * var84;
                        }

                        if (var151 > 0.0F) {
                           var9[var37 + var13] = var9[var37 + var13] + var151 * var84;
                        }

                        if (var161 > 0.0F) {
                           var9[var37 + var14] = var9[var37 + var14] + var161 * var84;
                        }

                        if (var162 > 0.0F) {
                           var9[var37 + -1] = var9[var37 + -1] + var162 * var84;
                        }

                        if (var163 > 0.0F) {
                           var9[var37 + 1] = var9[var37 + 1] + var163 * var84;
                        }

                        if (var164 > 0.0F) {
                           var9[var37 + var15] = var9[var37 + var15] + var164 * var84;
                        }

                        if (var165 > 0.0F) {
                           var9[var37 + var16] = var9[var37 + var16] + var165 * var84;
                        }

                        if (var166 > 0.0F) {
                           var9[var37 + var17] = var9[var37 + var17] + var166 * var84;
                        }
                     }
                  }
               }
            }
         }

         float[] var86 = var8;
         var8 = var9;
         var9 = var86;
         float[] var87 = var10;
         var10 = var11;
         var11 = var87;
      }

      if (var5 && var8 == var0) {
         return (float[])var8.clone();
      } else {
         return var5 && var6 <= 300000 ? (float[])var8.clone() : var8;
      }
   }

   private static float smoothF(float var0, float var1, float var2) {
      float var3 = (var2 - var0) / (var1 - var0);
      if (var3 <= 0.0F) {
         return 0.0F;
      } else {
         return var3 >= 1.0F ? 1.0F : var3 * var3 * (3.0F - 2.0F * var3);
      }
   }

   private static final class Scratch {
      float[] nextH;
      float[] ws;
      float[] nextWs;

      void ensure(int var1) {
         if (this.nextH == null || this.nextH.length < var1) {
            this.nextH = new float[var1];
            this.ws = new float[var1 << 1];
            this.nextWs = new float[var1 << 1];
         }
      }
   }
}
