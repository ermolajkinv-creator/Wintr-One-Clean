package com.nachofarm.runtime.c;

import java.util.Arrays;
import java.util.List;

public abstract class TypeK extends TypeB {
   public static int f(List var0) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      return var0.size() - 1;
   }

   public static List g(Object... var0) {
      List var1;
      if (var0.length > 0) {
         var1 = Arrays.asList(var0);
         com.nachofarm.runtime.k.TypeC.b(var1, "asList(...)");
      } else {
         var1 = TypeR.a;
      }

      return var1;
   }
}
