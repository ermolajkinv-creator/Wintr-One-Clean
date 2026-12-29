package com.nachofarm.farm;

import android.content.Context;

// $VF: synthetic class
public final class TypeUpperB implements Runnable {
   public final int a;
   public final FarmView b;
   public final int c;

   // $VF: synthetic method
   public TypeUpperB(FarmView var1, int var2, int var3) {
      this.a = var3;
      this.b = var1;
      this.c = var2;
   }

   @Override
   public final void run() {
      switch (this.a) {
         case 0:
            FarmView var9 = this.b;
            if (var9.isAttachedToWindow()) {
               int var8 = var9.a.j;
               int var7 = this.c;
               if (var8 == var7) {
                  String var4 = (String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var7));
                  Context var5 = var9.getContext();
                  com.nachofarm.runtime.k.TypeC.b(var5, "getContext(...)");
                  TypeP var6 = new TypeP(var5, "Салон ухода", var4, false, 8);
                  StringBuilder var10 = new StringBuilder("Собрать шерсть у котика «");
                  var10.append(var4);
                  var10.append("»? Мягко вычешем шерсть, а потом котик отдохнёт дома.");
                  var6.k(var10.toString());
                  TypeP.g(var6, "Собрать", "Отмена", new TypeX(var9, var7, 2), 4);
                  var9.u0 = var6.l();
               }
            }

            return;
         default:
            FarmView var3 = this.b;
            if (var3.isAttachedToWindow()) {
               int var1 = var3.a.j;
               int var2 = this.c;
               if (var1 == var2) {
                  var3.x(var2, true);
               }
            }
      }
   }
}
