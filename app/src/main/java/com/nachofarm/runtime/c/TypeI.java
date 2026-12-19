package com.nachofarm.runtime.c;

public abstract class TypeI extends TypeB {
   public static final void f(Object[] var0, Object[] var1, int var2, int var3, int var4) {
      com.nachofarm.runtime.k.TypeC.c(var0, "<this>");
      com.nachofarm.runtime.k.TypeC.c(var1, "destination");
      System.arraycopy(var0, var3, var1, var2, var4 - var3);
   }
}
