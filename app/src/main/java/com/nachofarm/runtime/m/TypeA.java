package com.nachofarm.runtime.m;

import com.nachofarm.runtime.k.TypeC;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

public final class TypeA extends com.nachofarm.runtime.l.TypeA {
   @Override
   public final int d() {
      return ThreadLocalRandom.current().nextInt(-3, 4);
   }

   @Override
   public final Random e() {
      ThreadLocalRandom var1 = ThreadLocalRandom.current();
      TypeC.b(var1, "current(...)");
      return var1;
   }
}
