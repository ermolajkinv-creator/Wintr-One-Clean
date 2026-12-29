package com.nachofarm.farm;

// $VF: synthetic class
public final class TypeL implements com.nachofarm.runtime.j.TypeA, com.nachofarm.runtime.j.TypeL {
   public final int a;

   // $VF: synthetic method
   public TypeL(int var1) {
      this.a = var1;
   }

   @Override
   public Object a() {
      switch (this.a) {
         case 0:
            return com.nachofarm.runtime.b.TypeE.c;
         default:
            int var1 = FarmView.A0;
            return com.nachofarm.runtime.b.TypeE.c;
      }
   }

   @Override
   public String b(Object var1) {
      com.nachofarm.runtime.b.TypeB pair = (com.nachofarm.runtime.b.TypeB) var1;
      com.nachofarm.runtime.k.TypeC.c(var1, "<destruct>");
      String var3 = (String)pair.a;
      boolean var2 = (Boolean)pair.b;
      StringBuilder var4 = new StringBuilder();
      String var6;
      if (var2) {
         var6 = "✓";
      } else {
         var6 = "○";
      }

      var4.append(var6);
      var4.append(' ');
      var4.append(var3);
      return var4.toString();
   }
}
