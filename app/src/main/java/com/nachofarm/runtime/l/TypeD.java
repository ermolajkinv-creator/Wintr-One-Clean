package com.nachofarm.runtime.l;

import java.io.Serializable;

public final class TypeD extends TypeE implements Serializable {
   @Override
   public final int a(int var1) {
      return TypeE.b.a(var1);
   }

   @Override
   public final float b() {
      return TypeE.b.b();
   }

   @Override
   public final int c() {
      return TypeE.b.c();
   }

   @Override
   public final int d() {
      throw null;
   }
}
