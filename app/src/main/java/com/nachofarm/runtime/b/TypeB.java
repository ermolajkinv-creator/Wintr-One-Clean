package com.nachofarm.runtime.b;

import java.io.Serializable;

public final class TypeB implements Serializable {
   public final Serializable a;
   public final Object b;

   public TypeB(Serializable var1, Object var2) {
      this.a = var1;
      this.b = var2;
   }

   @Override
   public final boolean equals(Object var1) {
      if (this == var1) {
         return true;
      }

      if (!(var1 instanceof TypeB)) {
         return false;
      }

      TypeB var2 = (TypeB)var1;
      Serializable var3 = var2.a;
      return !com.nachofarm.runtime.k.TypeC.a(this.a, var3) ? false : com.nachofarm.runtime.k.TypeC.a(this.b, var2.b);
   }

   @Override
   public final int hashCode() {
      int var2 = 0;
      Serializable var3 = this.a;
      int var1;
      if (var3 == null) {
         var1 = 0;
      } else {
         var1 = var3.hashCode();
      }

      Object var4 = this.b;
      if (var4 != null) {
         var2 = var4.hashCode();
      }

      return var1 * 31 + var2;
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder("(");
      var1.append(this.a);
      var1.append(", ");
      var1.append(this.b);
      var1.append(')');
      return var1.toString();
   }
}
