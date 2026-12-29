package com.nachofarm.runtime.k;

public abstract class TypeG {
   public static final TypeH a;

   static {
      Object var0 = null;

      label18: {
         TypeH var1;
         try {
            var1 = (TypeH)Class.forName("kotlin.reflect.jvm.internal.ReflectionFactoryImpl").newInstance();
         } catch (ClassCastException | ClassNotFoundException | InstantiationException | IllegalAccessException var2) {
            break label18;
         }

         var0 = var1;
      }

      if (var0 == null) {
         var0 = new TypeH();
      }

      a = (TypeH)var0;
   }
}
