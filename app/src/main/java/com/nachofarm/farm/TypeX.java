package com.nachofarm.farm;

import android.os.SystemClock;

// $VF: synthetic class
public final class TypeX implements com.nachofarm.runtime.j.TypeA {
   public final int a;
   public final FarmView b;
   public final int c;

   // $VF: synthetic method
   public TypeX(FarmView var1, int var2, int var3) {
      this.a = var3;
      this.b = var1;
      this.c = var2;
   }

   @Override
   public final Object a() {
      switch (this.a) {
         case 0:
            FarmView var24 = this.b;
            FarmState var20 = var24.a;
            if (var20.j == this.c) {
               long var14 = System.currentTimeMillis();
               int var11 = var20.j;
               String var21;
               if (var11 < 0) {
                  var21 = "Позови котика и приведи его в Сон-Центр.";
               } else {
                  long var13 = 30000;
                  var20.o[var11] = var14 + var13;
                  var20.j = -1;
                  StringBuilder var22 = new StringBuilder();
                  var22.append((String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var11)));
                  var22.append(" устроился на мягкой лежанке.");
                  var21 = var22.toString();
               }

               var24.u(var21, SystemClock.uptimeMillis());
            }

            return com.nachofarm.runtime.b.TypeE.c;
         case 1:
            FarmView var23 = this.b;
            FarmState var25 = var23.a;
            long var5 = System.currentTimeMillis();
            long[] var17 = var25.o;
            int var10 = this.c;
            long var12 = var17[var10];
            String var18;
            if (var12 == 0L) {
               var18 = "Котик уже вышел из Сон-Центра.";
            } else if (var12 > var5) {
               var18 = "Котик ещё спит. Дай ему немного времени.";
            } else if (var25.j >= 0) {
               var18 = "Сначала проводи своего спутника домой.";
            } else {
               var17[var10] = 0L;
               var25.g[var10] = 0L;
               var25.j = var10;
               StringBuilder var19 = new StringBuilder();
               var19.append((String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var10)));
               var19.append(" выспался и готов гулять.");
               var18 = var19.toString();
            }

            if (var23.a.j == var10) {
               var23.t0.clear();
               var23.q0 = var23.T - 24;
               var23.r0 = var23.U;
            }

            var23.u(var18, SystemClock.uptimeMillis());
            return com.nachofarm.runtime.b.TypeE.c;
         case 2:
            FarmView var16 = this.b;
            if (var16.a.j == this.c) {
               long var3 = SystemClock.uptimeMillis();
               var16.p0 = var3;
               var16.u(var16.a.c(System.currentTimeMillis()), var3);
            }

            return com.nachofarm.runtime.b.TypeE.c;
         case 3:
            FarmView var8;
            String var15;
            label52: {
               var8 = this.b;
               FarmState var7 = var8.a;
               int var1 = var7.j;
               int var2 = this.c;
               if (var1 == var2 && var2 >= 0) {
                  boolean[] var9 = var7.u;
                  if (var2 < var9.length) {
                     if (var9[var2]) {
                        var15 = "Портрет уже в альбоме.";
                     } else {
                        var9[var2] = true;
                        var7.d += 3;
                        var15 = "Портрет в альбоме! +3 монеты.";
                     }
                     break label52;
                  }
               }

               var15 = "Позови котика на прогулку и приходи в фотоуголок.";
            }

            var8.u(var15, SystemClock.uptimeMillis());
            return com.nachofarm.runtime.b.TypeE.c;
         default:
            this.b.x(this.c, false);
            return com.nachofarm.runtime.b.TypeE.c;
      }
   }
}
