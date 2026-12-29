package com.nachofarm.runtime.e;

import com.nachofarm.runtime.k.TypeC;
import java.lang.reflect.Method;

public abstract class TypeA {
   public static final Method a;

   static {
      Method[] var6 = Throwable.class.getMethods();
      if (var6 == null) {
         NullPointerException var11 = new NullPointerException();
         TypeC.d(var11);
         throw var11;
      }

      int var2 = var6.length;
      byte var1 = 0;
      int var0 = 0;

      Method var3;
      while (true) {
         var3 = null;
         Object var5 = null;
         if (var0 >= var2) {
            break;
         }

         Method var4 = var6[var0];
         if (TypeC.a(var4.getName(), "addSuppressed")) {
            Class[] var7 = var4.getParameterTypes();
            TypeC.b(var7, "getParameterTypes(...)");
            Class var10 = (Class)var5;
            if (var7.length == 1) {
               var10 = var7[0];
            }

            if (TypeC.a(var10, Throwable.class)) {
               var3 = var4;
               break;
            }
         }

         var0++;
      }

      a = var3;
      var2 = var6.length;
      var0 = var1;

      while (var0 < var2 && !TypeC.a(var6[var0].getName(), "getSuppressed")) {
         var0++;
      }
   }
}
