package com.nachofarm.farm;

import android.content.Context;
import android.graphics.PointF;
import android.graphics.RectF;
import android.os.SystemClock;

// $VF: synthetic class
public final class TypeUpperA implements com.nachofarm.runtime.j.TypeA {
   public final int a;
   public final FarmView b;
   public final int c;
   public final boolean d;
   public final boolean e;
   public final TypeUpperC f;

   // $VF: synthetic method
   public TypeUpperA(int var1, FarmView var2, int var3, boolean var4, boolean var5, TypeUpperC var6) {
      this.a = var1;
      this.b = var2;
      this.c = var3;
      this.d = var4;
      this.e = var5;
      this.f = var6;
   }

   @Override
   public final Object a() {
      com.nachofarm.runtime.d.TypeA var20 = TypeA.f;
      int var3 = var20.a();
      int var4 = this.a;
      FarmView var15 = this.b;
      int var2 = this.c;
      boolean var7 = this.e;
      TypeUpperC var16 = this.f;
      if (var4 < var3) {
         TypeA var17 = (TypeA)var20.get(var4);
         FarmState var14 = var15.a;
         var3 = var14.m[var2];
         long var12 = System.currentTimeMillis();
         com.nachofarm.runtime.k.TypeC.c(var17, "care");
         int[] var18 = var14.m;
         String var32;
         if (var18[var2] >= 20) {
            var32 = "Вы уже лучшие друзья!";
         } else {
            long[] var19 = var14.n;
            var4 = var20.a();
            long var10 = var19[var17.ordinal() + var4 * var2] - var12;
            long var8 = var10;
            if (var10 < 0L) {
               var8 = 0L;
            }

            if (var8 > 0L) {
               var32 = "Попробуй чуть позже.";
            } else {
               int var5 = var14.d;
               var4 = var17.c;
               if (var5 < var4) {
                  var32 = "Рыбное печенье стоит 2 монеты.";
               } else {
                  label93: {
                     if (var17 == TypeA.e) {
                        var5 = var14.q;
                        if (var5 <= 0) {
                           var32 = "Рыбку можно поймать у пруда.";
                           break label93;
                        }

                        var14.q = var5 - 1;
                     }

                     var5 = var18[var2];
                     var5 = Math.min(var17.b, 20 - var5);
                     var14.d -= var4;
                     var18[var2] += var5;
                     var4 = var20.a();
                     var19[var17.ordinal() + var4 * var2] = var12 + 12000;
                     var4 = var17.ordinal();
                     String var31;
                     if (var4 != 0) {
                        if (var4 != 1) {
                           if (var4 != 2) {
                              if (var4 != 3) {
                                 throw new com.nachofarm.runtime.b.TypeA();
                              }

                              var31 = "Рыбка пришлась по вкусу";
                           } else {
                              var31 = "Печенье пришлось по вкусу";
                           }
                        } else {
                           var31 = "Отличная игра";
                        }
                     } else {
                        var31 = "Тихое мурчание";
                     }

                     StringBuilder var39 = new StringBuilder();
                     var39.append(var31);
                     var39.append("! +");
                     var39.append(var5);
                     var39.append(" к дружбе");
                     var32 = var39.toString();
                  }
               }
            }
         }

         long var30 = SystemClock.uptimeMillis();
         if (var15.a.m[var2] > var3) {
            var15.w0 = var17;
            boolean var6;
            if (this.d && var17 == TypeA.d) {
               var6 = true;
            } else {
               var6 = false;
            }

            var15.v0 = var6;
            float var1;
            if (var7) {
               var1 = var15.q0;
            } else {
               var1 = var16.b;
            }

            var15.y0 = var1;
            if (var7) {
               var1 = var15.r0;
            } else {
               var1 = var16.a.bottom;
            }

            var15.z0 = var1;
            var15.x0 = var30;
         }

         var15.u(var32, var30);
      } else if (var7) {
         PointF var40 = new PointF(var16.b, var16.c);
         TypeUpperD var36 = TypeUpperD.i;
         RectF var33 = var16.a;
         com.nachofarm.runtime.k.TypeC.c(var33, "area");
         var15.A(var40, new TypeUpperC(var33, var16.b, var16.c, var36, var16.e));
         var15.u("Идём домой через калитку.", SystemClock.uptimeMillis());
      } else {
         FarmState var34 = var15.a;
         if (var34.j < 0 && var34.g[var2] <= System.currentTimeMillis()) {
            String var35 = (String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var16.e));
            Context var37 = var15.getContext();
            com.nachofarm.runtime.k.TypeC.b(var37, "getContext(...)");
            TypeP var38 = new TypeP(var37, "Прогулка с котиком", var35, false, 8);
            StringBuilder var41 = new StringBuilder("Взять с собой котика «");
            var41.append(var35);
            var41.append("»? Он пойдёт рядом. Проводить его домой можно в любой момент.");
            var38.k(var41.toString());
            TypeP.g(var38, "Взять", "Отмена", new TypeF(var15, var16, 1), 4);
            var15.u0 = var38.l();
         } else {
            var15.u(var15.a.a(var2, System.currentTimeMillis()), SystemClock.uptimeMillis());
         }
      }

      return com.nachofarm.runtime.b.TypeE.c;
   }
}
