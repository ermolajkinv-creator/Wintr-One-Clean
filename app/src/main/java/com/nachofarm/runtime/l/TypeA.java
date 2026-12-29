package com.nachofarm.runtime.l;

import java.util.Random;

public abstract class TypeA extends TypeE {
   @Override
   public final int a(int var1) {
      int var2 = this.e().nextInt();
      return -var1 >> 31 & var2 >>> 32 - var1;
   }

   @Override
   public final float b() {
      return this.e().nextFloat();
   }

   @Override
   public final int c() {
      return this.e().nextInt();
   }

   public abstract Random e();
}
