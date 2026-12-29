package com.nachofarm.runtime.c;

import java.util.RandomAccess;

public final class TypeE extends TypeF implements RandomAccess {
   public final TypeF a;
   public final int b;
   public final int c;

   public TypeE(TypeF var1, int var2, int var3) {
      com.nachofarm.runtime.k.TypeC.c(var1, "list");
      this.a = var1;
      this.b = var2;
      TypeB.a(var2, var3, var1.a());
      this.c = var3 - var2;
   }

   @Override
   public final int a() {
      return this.c;
   }

   @Override
   public final Object get(int var1) {
      int var2 = this.c;
      if (var1 >= 0 && var1 < var2) {
         var2 = this.b;
         return this.a.get(var2 + var1);
      } else {
         StringBuilder var3 = new StringBuilder("index: ");
         var3.append(var1);
         var3.append(", size: ");
         var3.append(var2);
         throw new IndexOutOfBoundsException(var3.toString());
      }
   }
}
