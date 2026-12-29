package com.nachofarm.runtime.b;

public final class TypeE {
   public static final TypeE b = new TypeE(0);
   public static final TypeE c = new TypeE(1);
   public final int a;

   // $VF: synthetic method
   public TypeE(int var1) {
      this.a = var1;
   }

   @Override
   public String toString() {
      switch (this.a) {
         case 1:
            return "kotlin.Unit";
         default:
            return super.toString();
      }
   }
}
