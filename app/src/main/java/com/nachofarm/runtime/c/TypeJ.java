package com.nachofarm.runtime.c;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

public abstract class TypeJ extends TypeP {
   public static final int j(List var0, int var1) {
      if (var1 >= 0 && var1 <= TypeK.f(var0)) {
         return TypeK.f(var0) - var1;
      }

      StringBuilder var2 = new StringBuilder("Element index ");
      var2.append(var1);
      var2.append(" must be in range [");
      var2.append(new com.nachofarm.runtime.n.TypeC(0, TypeK.f(var0), 1));
      var2.append("].");
      throw new IndexOutOfBoundsException(var2.toString());
   }

   public static final int k(List var0, int var1) {
      if (var1 >= 0 && var1 <= var0.size()) {
         return var0.size() - var1;
      }

      StringBuilder var2 = new StringBuilder("Position index ");
      var2.append(var1);
      var2.append(" must be in range [");
      var2.append(new com.nachofarm.runtime.n.TypeC(0, var0.size(), 1));
      var2.append("].");
      throw new IndexOutOfBoundsException(var2.toString());
   }

   public static String l(Collection var0, String var1, String var2, String var3, com.nachofarm.runtime.j.TypeL var4, int var5) {
      if ((var5 & 2) != 0) {
         var2 = "";
      }

      if ((var5 & 4) != 0) {
         var3 = "";
      }

      if ((var5 & 32) != 0) {
         var4 = null;
      }

      com.nachofarm.runtime.k.TypeC.c(var2, "prefix");
      com.nachofarm.runtime.k.TypeC.c(var3, "postfix");
      StringBuilder var7 = new StringBuilder();
      var7.append((CharSequence)var2);
      Iterator var8 = var0.iterator();
      var5 = 0;

      while (var8.hasNext()) {
         Object var10 = var8.next();
         boolean var6 = true;
         if (++var5 > 1) {
            var7.append((CharSequence)var1);
         }

         if (var4 != null) {
            var7.append((CharSequence)var4.b(var10));
         } else {
            if (var10 != null) {
               var6 = var10 instanceof CharSequence;
            }

            if (var6) {
               var7.append((CharSequence)var10);
            } else if (var10 instanceof Character) {
               var7.append(((Character)var10).charValue());
            } else {
               var7.append((CharSequence)String.valueOf(var10));
            }
         }
      }

      var7.append((CharSequence)var3);
      String var9 = var7.toString();
      com.nachofarm.runtime.k.TypeC.b(var9, "toString(...)");
      return var9;
   }

   public static ArrayList m(List var0, Iterable var1) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      if (var1 instanceof Collection) {
         int var2 = var0.size();
         Collection elements = (Collection) var1;
         ArrayList var3 = new ArrayList(elements.size() + var2);
         var3.addAll(var0);
         var3.addAll(elements);
         return var3;
      } else {
         ArrayList result = new ArrayList(var0);
         TypeP.i(result, var1);
         return result;
      }
   }
}
