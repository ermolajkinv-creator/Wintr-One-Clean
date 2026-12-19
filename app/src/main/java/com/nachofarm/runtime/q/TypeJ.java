package com.nachofarm.runtime.q;

public abstract class TypeJ extends TypeH {
   public static final int f(String var0, String var1, int var2, boolean var3) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      com.nachofarm.runtime.k.TypeC.c(var1, "string");
      if (!var3) {
         var2 = var0.indexOf(var1, var2);
      } else {
         int var5 = var0.length();
         int var4 = var2;
         if (var2 < 0) {
            var4 = 0;
         }

         int var6 = var0.length();
         var2 = var5;
         if (var5 > var6) {
            var2 = var6;
         }

         var5 = (new com.nachofarm.runtime.n.TypeC(var4, var2, 1)).b;
         var2 = var4;
         if (var4 <= var5) {
            while (true) {
               var4 = var1.length();
               boolean var7;
               if (!var3) {
                  var7 = var1.regionMatches(0, var0, var2, var4);
               } else {
                  var7 = var1.regionMatches(var3, 0, var0, var2, var4);
               }

               if (var7) {
                  return var2;
               }

               if (var2 == var5) {
                  break;
               }

               var2++;
            }
         }

         var2 = -1;
      }

      return var2;
   }

   // $VF: synthetic method
   public static int g(int var0, int var1, String var2, String var3) {
      if ((var1 & 2) != 0) {
         var0 = 0;
      }

      return f(var2, var3, var0, false);
   }

   public static String h(String var0) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      com.nachofarm.runtime.k.TypeC.c(var0, "missingDelimiterValue");
      int var1 = g(0, 6, var0, " · ");
      if (var1 != -1) {
         var0 = var0.substring(3 + var1, var0.length());
         com.nachofarm.runtime.k.TypeC.b(var0, "substring(...)");
      }

      return var0;
   }

   public static String i(String var0) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      com.nachofarm.runtime.k.TypeC.c(var0, "missingDelimiterValue");
      int var1 = var0.lastIndexOf(46, var0.length() - 1);
      if (var1 != -1) {
         var0 = var0.substring(var1 + 1, var0.length());
         com.nachofarm.runtime.k.TypeC.b(var0, "substring(...)");
      }

      return var0;
   }

   public static String j(String var0) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      com.nachofarm.runtime.k.TypeC.c(var0, "missingDelimiterValue");
      int var1 = g(0, 6, var0, " · ");
      if (var1 != -1) {
         var0 = var0.substring(0, var1);
         com.nachofarm.runtime.k.TypeC.b(var0, "substring(...)");
      }

      return var0;
   }
}
