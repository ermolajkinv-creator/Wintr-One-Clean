package com.nachofarm.farm;

import android.content.SharedPreferences.Editor;
import android.os.SystemClock;
import android.view.KeyEvent.Callback;
import com.nachofarm.game.FarmActivity;
import java.util.Iterator;

// $VF: synthetic class
public final class TypeF implements com.nachofarm.runtime.j.TypeA {
   public final int a;
   public final Callback b;
   public final Object c;

   // $VF: synthetic method
   public TypeF(Callback var1, Object var2, int var3) {
      this.a = var3;
      this.b = var1;
      this.c = var2;
   }

   @Override
   public final Object a() {
      Object var10 = this.c;
      Callback var9 = this.b;
      switch (this.a) {
         case 0:
            int var1 = FarmActivity.d;
            Editor var25 = ((FarmActivity)var9).a().edit();
            FarmState var27 = (FarmState)var10;
            long[] var12 = var27.a;
            int var3 = 0;
            int var2 = 0;

            for (int var15 = 0; var2 < 6; var15++) {
               long var7 = var12[var2];
               StringBuilder var29 = new StringBuilder("plot");
               var29.append(var15);
               var25.putLong(var29.toString(), var7);
               var2++;
            }

            var25.putInt("corn", var27.b);
            var25.putInt("chips", var27.c);
            var25.putInt("coins", var27.d);
            var25.putInt("delivered", var27.e);
            var25.putLong("boost", var27.f);
            var12 = var27.g;
            int var4 = var12.length;
            var2 = 0;

            for (int var16 = 0; var2 < var4; var16++) {
               long var23 = var12[var2];
               StringBuilder var30 = new StringBuilder("catTrim");
               var30.append(CatCatalog.saveId(var16));
               var25.putLong(var30.toString(), var23);
               var2++;
            }

            var25.putInt("salonNachos", var27.h);
            var25.putInt("catNachos", var27.i);
            var25.putInt("followingCatId", CatCatalog.saveId(var27.j));
            var25.putLong("speedUntil", var27.k);
            var25.putBoolean("doubleTrim", var27.l);
            var25.putInt("fish", var27.q);
            var25.putInt("apples", var27.r);
            var25.putLong("fishingReadyAt", var27.s);
            var25.putLong("orchardReadyAt", var27.t);
            var25.putBoolean("welcomeRewardClaimed", var27.v);
            int[] var31 = var27.m;
            var4 = var31.length;
            var1 = 0;

            for (int var19 = var3; var19 < var4; var1++) {
               int var5 = var31[var19];
               var3 = CatCatalog.saveId(var1);
               StringBuilder var33 = new StringBuilder("friendship");
               var33.append(var3);
               var25.putInt(var33.toString(), var5);
               StringBuilder var34 = new StringBuilder("nap");
               var34.append(var3);
               var25.putLong(var34.toString(), var27.o[var1]);
               StringBuilder var35 = new StringBuilder("portrait");
               var35.append(var3);
               var25.putBoolean(var35.toString(), var27.u[var1]);
               Iterator var36 = TypeA.f.iterator();

               while (true) {
                  com.nachofarm.runtime.c.TypeC var13 = (com.nachofarm.runtime.c.TypeC)var36;
                  if (!var13.hasNext()) {
                     var19++;
                     break;
                  }

                  TypeA var37 = (TypeA)var13.next();
                  StringBuilder var14 = new StringBuilder("care");
                  var14.append(var3);
                  var14.append('_');
                  var14.append(var37.ordinal());
                  String var38 = var14.toString();
                  var5 = TypeA.f.a();
                  int var6 = var37.ordinal();
                  var25.putLong(var38, var27.n[var6 + var5 * var1]);
               }
            }

            var25.apply();
            return com.nachofarm.runtime.b.TypeE.c;
         default:
            FarmView var24 = (FarmView)var9;
            FarmState var11 = var24.a;
            if (var11.j < 0) {
               TypeUpperC var26 = (TypeUpperC)var10;
               String var28 = var11.a(var26.e, System.currentTimeMillis());
               if (var24.a.j == var26.e) {
                  var24.t0.clear();
                  var24.q0 = var26.b;
                  var24.r0 = var26.a.bottom - 3;
               }

               var24.u(var28, SystemClock.uptimeMillis());
            }

            return com.nachofarm.runtime.b.TypeE.c;
      }
   }
}
