package com.nachofarm.runtime.n;

public final class TypeC extends TypeA {
   public static final TypeC d = new TypeC(1, 0, 1);

   public TypeC(int start, int end, int step) { super(start, end, step); }

   @Override
   public final boolean equals(Object var1) {
      if (var1 instanceof TypeC) {
         if (this.isEmpty() && ((TypeC)var1).isEmpty()) {
            return true;
         }

         TypeC var4 = (TypeC)var1;
         int var2 = var4.a;
         if (super.a == var2) {
            var2 = var4.b;
            if (super.b == var2) {
               return true;
            }
         }
      }

      return false;
   }

   @Override
   public final int hashCode() {
      int var1;
      if (this.isEmpty()) {
         var1 = -1;
      } else {
         var1 = super.a * 31 + super.b;
      }

      return var1;
   }

   @Override
   public final boolean isEmpty() {
      boolean var1;
      if (super.a > super.b) {
         var1 = true;
      } else {
         var1 = false;
      }

      return var1;
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder();
      var1.append(super.a);
      var1.append("..");
      var1.append(super.b);
      return var1.toString();
   }
}
