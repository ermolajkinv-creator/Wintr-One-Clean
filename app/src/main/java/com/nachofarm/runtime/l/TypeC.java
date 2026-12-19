package com.nachofarm.runtime.l;

import java.util.Random;

public final class TypeC extends TypeA {
   public final TypeB c = new TypeB();

   @Override
   public final Random e() {
      Object var1 = this.c.get();
      com.nachofarm.runtime.k.TypeC.b(var1, "get(...)");
      return (Random)var1;
   }
}
