package com.nachofarm.farm;

// $VF: synthetic class
public final class TypeY implements com.nachofarm.runtime.j.TypeA {
   public final boolean a;
   public final com.nachofarm.runtime.j.TypeA b;
   public final FarmView c;
   public final int d;

   // $VF: synthetic method
   public TypeY(boolean var1, com.nachofarm.runtime.j.TypeA var2, FarmView var3, int var4) {
      this.a = var1;
      this.b = var2;
      this.c = var3;
      this.d = var4;
   }

   @Override
   public final Object a() {
      boolean var2 = this.a;
      com.nachofarm.runtime.j.TypeA var3 = this.b;
      if (var2) {
         var3.a();
      } else {
         int var1 = this.d;
         this.c.y(var1 + 1, var3);
      }

      return com.nachofarm.runtime.b.TypeE.c;
   }
}
