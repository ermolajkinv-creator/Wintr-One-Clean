package com.nachofarm.runtime.l;

import java.io.Serializable;

public final class TypeF extends TypeE implements Serializable {
   public int c;
   public int d;
   public int e;
   public int f;
   public int g;
   public int h;

   @Override
   public final int a(int var1) {
      int var2 = this.c();
      return -var1 >> 31 & var2 >>> 32 - var1;
   }

   @Override
   public final int c() {
      int var1 = this.c;
      int var2 = var1 ^ var1 >>> 2;
      this.c = this.d;
      this.d = this.e;
      this.e = this.f;
      var1 = this.g;
      this.f = var1;
      var1 = var2 ^ var2 << 1 ^ var1 ^ var1 << 4;
      this.g = var1;
      var2 = this.h + 362437;
      this.h = var2;
      return var1 + var2;
   }
}
