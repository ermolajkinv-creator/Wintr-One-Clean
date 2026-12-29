package com.nachofarm.runtime.c;

public abstract class TypeB {
   public static void a(int var0, int var1, int var2) {
      if (var0 < 0 || var1 > var2) {
         StringBuilder var4 = new StringBuilder("fromIndex: ");
         var4.append(var0);
         var4.append(", toIndex: ");
         var4.append(var1);
         var4.append(", size: ");
         var4.append(var2);
         throw new IndexOutOfBoundsException(var4.toString());
      } else if (var0 > var1) {
         StringBuilder var3 = new StringBuilder("fromIndex: ");
         var3.append(var0);
         var3.append(" > toIndex: ");
         var3.append(var1);
         throw new IllegalArgumentException(var3.toString());
      }
   }

   public static int b(int var0, int var1, int var2) {
      if (var1 <= var2) {
         if (var0 < var1) {
            return var1;
         } else {
            return var0 > var2 ? var2 : var0;
         }
      } else {
         StringBuilder var3 = new StringBuilder("Cannot coerce value to an empty range: maximum ");
         var3.append(var2);
         var3.append(" is less than minimum ");
         var3.append(var1);
         var3.append('.');
         throw new IllegalArgumentException(var3.toString());
      }
   }

   public static final Class c(com.nachofarm.runtime.o.TypeA var0) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      Class var2 = ((com.nachofarm.runtime.k.TypeA)var0).a();
      if (!var2.isPrimitive()) {
         return var2;
      }

      String var1 = var2.getName();
      switch (var1.hashCode()) {
         case -1325958191:
            if (var1.equals("double")) {
               var2 = Double.class;
            }
            break;
         case 104431:
            if (var1.equals("int")) {
               var2 = Integer.class;
            }
            break;
         case 3039496:
            if (var1.equals("byte")) {
               var2 = Byte.class;
            }
            break;
         case 3052374:
            if (var1.equals("char")) {
               var2 = Character.class;
            }
            break;
         case 3327612:
            if (var1.equals("long")) {
               var2 = Long.class;
            }
            break;
         case 3625364:
            if (var1.equals("void")) {
               var2 = Void.class;
            }
            break;
         case 64711720:
            if (var1.equals("boolean")) {
               var2 = Boolean.class;
            }
            break;
         case 97526364:
            if (var1.equals("float")) {
               var2 = Float.class;
            }
            break;
         case 109413500:
            if (var1.equals("short")) {
               var2 = Short.class;
            }
      }

      return var2;
   }

   public static int d(int var0) {
      if (var0 >= 0) {
         if (var0 < 3) {
            var0++;
         } else if (var0 < 1073741824) {
            var0 = (int)(var0 / 0.75F + 1.0F);
         } else {
            var0 = Integer.MAX_VALUE;
         }
      }

      return var0;
   }

   public static com.nachofarm.runtime.n.TypeC e(int var0, int var1) {
      if (var1 <= Integer.MIN_VALUE) {
         com.nachofarm.runtime.n.TypeC var2 = com.nachofarm.runtime.n.TypeC.d;
         return com.nachofarm.runtime.n.TypeC.d;
      } else {
         return new com.nachofarm.runtime.n.TypeC(var0, var1 - 1, 1);
      }
   }
}
