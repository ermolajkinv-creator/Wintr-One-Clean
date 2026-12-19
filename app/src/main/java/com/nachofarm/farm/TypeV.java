package com.nachofarm.farm;

import android.content.Context;
import android.os.SystemClock;
import com.nachofarm.runtime.b.TypeB;
import java.util.Iterator;
import java.util.List;

// $VF: synthetic class
public final class TypeV implements com.nachofarm.runtime.j.TypeA {
   public final int a;
   public final FarmView b;

   // $VF: synthetic method
   public TypeV(FarmView var1, int var2) {
      this.a = var2;
      this.b = var1;
   }

   @Override
   public final Object a() {
      switch (this.a) {
         case 0:
            FarmView var12 = this.b;
            FarmState var5 = var12.a;
            List var14 = var5.b();
            String var4 = com.nachofarm.runtime.c.TypeJ.l(var14, "\n", null, null, new TypeL(2), 30);
            String var10;
            if (var5.v) {
               var10 = "Награда получена";
            } else {
               var10 = "Награда за все задания — 12 монет";
            }

            Context var6 = var12.getContext();
            com.nachofarm.runtime.k.TypeC.b(var6, "getContext(...)");
            TypeP var11 = new TypeP(var6, "Первые задания", var10, false, 8);
            var11.k(var4);
            label52:
            if (!var5.v) {
               if (!var14.isEmpty()) {
                  Iterator var15 = var14.iterator();

                  while (var15.hasNext()) {
                     if (!(Boolean)((TypeB)var15.next()).b) {
                        break label52;
                     }
                  }
               }

               TypeP.g(var11, "Забрать 12 монет", null, new TypeV(var12, 1), 6);
            }

            var12.u0 = var11.l();
            return com.nachofarm.runtime.b.TypeE.c;
         case 1:
            FarmView var2 = this.b;
            FarmState var8 = var2.a;
            String var9;
            if (var8.v) {
               var9 = "Награда уже получена.";
            } else {
               label40: {
                  List var3 = var8.b();
                  if (!var3.isEmpty()) {
                     Iterator var13 = var3.iterator();

                     while (var13.hasNext()) {
                        if (!(Boolean)((TypeB)var13.next()).b) {
                           var9 = "Закончи первые задания, чтобы забрать награду.";
                           break label40;
                        }
                     }
                  }

                  var8.v = true;
                  var8.d += 12;
                  var9 = "Первые шаги сделаны! +12 монет.";
               }
            }

            var2.u(var9, SystemClock.uptimeMillis());
            return com.nachofarm.runtime.b.TypeE.c;
         case 2:
            FarmView var7 = this.b;
            var7.c.a();
            var7.invalidate();
            return com.nachofarm.runtime.b.TypeE.c;
         case 3:
            TypeL var1 = new TypeL(1);
            this.b.y(0, var1);
            return com.nachofarm.runtime.b.TypeE.c;
         default:
            this.b.v();
            return com.nachofarm.runtime.b.TypeE.c;
      }
   }
}
