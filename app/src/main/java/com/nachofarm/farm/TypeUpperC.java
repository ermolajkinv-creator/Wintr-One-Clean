package com.nachofarm.farm;

import android.graphics.RectF;

public final class TypeUpperC {
   public final RectF a;
   public final float b;
   public final float c;
   public final TypeUpperD d;
   public final int e;

   public TypeUpperC(RectF var1, float var2, float var3, TypeUpperD var4, int var5) {
      com.nachofarm.runtime.k.TypeC.c(var1, "area");
      com.nachofarm.runtime.k.TypeC.c(var4, "station");
      this.a = var1;
      this.b = var2;
      this.c = var3;
      this.d = var4;
      this.e = var5;
   }

   @Override
   public final boolean equals(Object var1) {
      if (this == var1) {
         return true;
      } else if (!(var1 instanceof TypeUpperC)) {
         return false;
      } else {
         TypeUpperC var2 = (TypeUpperC)var1;
         RectF var3 = var2.a;
         if (!com.nachofarm.runtime.k.TypeC.a(this.a, var3)) {
            return false;
         } else if (Float.compare(this.b, var2.b) != 0) {
            return false;
         } else if (Float.compare(this.c, var2.c) != 0) {
            return false;
         } else {
            return this.d != var2.d ? false : this.e == var2.e;
         }
      }
   }

   @Override
   public final int hashCode() {
      int var3 = this.a.hashCode();
      int var2 = Float.floatToIntBits(this.b);
      int var1 = Float.floatToIntBits(this.c);
      return (this.d.hashCode() + (var1 + (var2 + var3 * 31) * 31) * 31) * 31 + this.e;
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder("Spot(area=");
      var1.append(this.a);
      var1.append(", footX=");
      var1.append(this.b);
      var1.append(", footY=");
      var1.append(this.c);
      var1.append(", station=");
      var1.append(this.d);
      var1.append(", index=");
      var1.append(this.e);
      var1.append(')');
      return var1.toString();
   }
}
