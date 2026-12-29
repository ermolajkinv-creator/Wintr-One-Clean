package com.nachofarm.runtime.c;

import java.util.Collection;

public abstract class TypeL extends TypeK {
   public static int h(Iterable var0) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      int var1;
      if (var0 instanceof Collection) {
         var1 = ((Collection)var0).size();
      } else {
         var1 = 10;
      }

      return var1;
   }
}
