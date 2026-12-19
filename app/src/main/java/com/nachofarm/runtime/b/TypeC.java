package com.nachofarm.runtime.b;

import java.io.Serializable;

public final class TypeC implements Serializable {
   public final Throwable a;

   public TypeC(Throwable var1) {
      this.a = var1;
   }

   @Override
   public final boolean equals(Object var1) {
      if (var1 instanceof TypeC) {
         Throwable var3 = ((TypeC)var1).a;
         if (com.nachofarm.runtime.k.TypeC.a(this.a, var3)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public final int hashCode() {
      return this.a.hashCode();
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder("Failure(");
      var1.append(this.a);
      var1.append(')');
      return var1.toString();
   }
}
