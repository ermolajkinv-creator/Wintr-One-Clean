package com.nachofarm.runtime.n;

import java.util.Iterator;

public class TypeA implements Iterable {
   public final int a;
   public final int b;
   public final int c;

   public TypeA(int var1, int var2, int var3) {
      if (var3 != 0) {
         if (var3 != Integer.MIN_VALUE) {
            this.a = var1;
            if (var3 > 0) {
               if (var1 < var2) {
                  int var4 = var2 % var3;
                  if (var4 < 0) {
                     var4 += var3;
                  }

                  var1 %= var3;
                  if (var1 < 0) {
                     var1 += var3;
                  }

                  var1 = (var4 - var1) % var3;
                  if (var1 < 0) {
                     var1 += var3;
                  }

                  var2 -= var1;
               }
            } else {
               if (var3 >= 0) {
                  throw new IllegalArgumentException("Step is zero.");
               }

               if (var1 > var2) {
                  int var5 = -var3;
                  var1 %= var5;
                  if (var1 < 0) {
                     var1 += var5;
                  }

                  int var10 = var2 % var5;
                  if (var10 < 0) {
                     var10 += var5;
                  }

                  var1 = (var1 - var10) % var5;
                  if (var1 < 0) {
                     var1 += var5;
                  }

                  var2 += var1;
               }
            }

            this.b = var2;
            this.c = var3;
         } else {
            throw new IllegalArgumentException("Step must be greater than Int.MIN_VALUE to avoid overflow on negation.");
         }
      } else {
         throw new IllegalArgumentException("Step must be non-zero.");
      }
   }

   @Override
   public boolean equals(Object var1) {
      if (!(var1 instanceof TypeA)) return false;
      TypeA other = (TypeA) var1;
      return (isEmpty() && other.isEmpty()) ||
             (a == other.a && b == other.b && c == other.c);
   }

   @Override
   public int hashCode() {
      int var1;
      if (this.isEmpty()) {
         var1 = -1;
      } else {
         var1 = (this.a * 31 + this.b) * 31 + this.c;
      }

      return var1;
   }

   public boolean isEmpty() {
      int var1 = this.c;
      boolean var4 = false;
      int var2 = this.b;
      int var3 = this.a;
      if (var1 > 0 ? var3 > var2 : var3 < var2) {
         var4 = true;
      }

      return var4;
   }

   @Override
   public final Iterator iterator() {
      return new TypeB(this.a, this.b, this.c);
   }

   @Override
   public String toString() {
      int var3 = this.b;
      int var1 = this.a;
      int var2 = this.c;
      StringBuilder var4 = new StringBuilder();
      if (var2 > 0) {
         var4.append(var1);
         var4.append("..");
         var4.append(var3);
         var4.append(" step ");
         var4.append(var2);
      } else {
         var4.append(var1);
         var4.append(" downTo ");
         var4.append(var3);
         var4.append(" step ");
         var4.append(-var2);
      }

      return var4.toString();
   }
}
