package com.nachofarm.runtime.l;

public abstract class TypeE {
   public static final TypeD a = new TypeD();
   public static final TypeA b;

   static {
      Integer var0 = com.nachofarm.runtime.g.TypeA.a;
      TypeA var1;
      if (var0 != null && var0 < 34) {
         var1 = new TypeC();
      } else {
         var1 = new com.nachofarm.runtime.m.TypeA();
      }

      b = var1;
   }

   public abstract int a(int var1);

   public float b() {
      return this.a(24) / 1.6777216E7F;
   }

   public abstract int c();

   public int d() {
      int var1;
      int var2;
      do {
         var2 = this.c() >>> 1;
         var1 = var2 % 7;
      } while (var2 - var1 + 6 < 0);

      return -3 + var1;
   }
}
