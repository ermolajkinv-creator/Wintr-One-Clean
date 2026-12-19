package com.nachofarm.runtime.g;

public abstract class TypeA {
   public static final Integer a;

   static {
      Object var2 = null;

      Integer var5;
      label37: {
         label36:
         try {
            var5 = (Integer)Class.forName("android.os.Build$VERSION").getField("SDK_INT").get(null);
            if (var5 instanceof Integer) {
               var5 = var5;
               break label37;
            }
         } finally {
            break label36;
         }

         var5 = null;
      }

      Integer var1 = (Integer)var2;
      if (var5 != null) {
         var1 = (Integer)var2;
         if (var5.intValue() > 0) {
            var1 = var5;
         }
      }

      a = var1;
   }
}
