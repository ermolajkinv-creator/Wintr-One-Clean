package com.nachofarm.runtime.c;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;

public abstract class TypeP extends TypeO {
   public static void i(ArrayList var0, Iterable var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      if (var1 instanceof Collection) {
         var0.addAll((Collection)var1);
      } else {
         Iterator var2 = var1.iterator();

         while (var2.hasNext()) {
            var0.add(var2.next());
         }
      }
   }
}
