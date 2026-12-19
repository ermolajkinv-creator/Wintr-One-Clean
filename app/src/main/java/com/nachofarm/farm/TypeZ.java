package com.nachofarm.farm;

import android.graphics.PointF;
import android.os.SystemClock;

// $VF: synthetic class
public final class TypeZ implements com.nachofarm.runtime.j.TypeA {
   public final FarmView a;
   public final PointF b;
   public final String c;

   // $VF: synthetic method
   public TypeZ(FarmView var1, PointF var2, String var3) {
      this.a = var1;
      this.b = var2;
      this.c = var3;
   }

   @Override
   public final Object a() {
      FarmView var1 = this.a;
      if (var1.A(this.b, null)) {
         StringBuilder var2 = new StringBuilder("Идём: ");
         var2.append(this.c);
         var1.k0 = var2.toString();
         var1.l0 = SystemClock.uptimeMillis() + 3200;
         var1.invalidate();
      }

      return com.nachofarm.runtime.b.TypeE.c;
   }
}
