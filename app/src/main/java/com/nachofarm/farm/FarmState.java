package com.nachofarm.farm;

import com.nachofarm.runtime.b.TypeB;
import java.util.List;

public final class FarmState {
   public final long[] a;
   public int b;
   public int c;
   public int d;
   public int e;
   public long f;
   public final long[] g;
   public int h;
   public int i;
   public int j;
   public long k;
   public boolean l;
   public final int[] m;
   public final long[] n;
   public final long[] o;
   public final long p;
   public int q;
   public int r;
   public long s;
   public long t;
   public final boolean[] u;
   public boolean v;
   public final List w;

   public FarmState(
      long[] var1,
      int var2,
      int var3,
      int var4,
      int var5,
      long var6,
      long[] var8,
      int var9,
      int var10,
      int var11,
      long var12,
      boolean var14,
      int[] var15,
      long[] var16,
      long[] var17,
      long var18,
      int var20,
      int var21,
      long var22,
      long var24,
      boolean[] var26,
      boolean var27
   ) {
      com.nachofarm.runtime.k.TypeC.c(var8, "trimReadyAt");
      this.a = var1;
      this.b = var2;
      this.c = var3;
      this.d = var4;
      this.e = var5;
      this.f = var6;
      this.g = var8;
      this.h = var9;
      this.i = var10;
      this.j = var11;
      this.k = var12;
      this.l = var14;
      this.m = var15;
      this.n = var16;
      this.o = var17;
      this.p = var18;
      this.q = var20;
      this.r = var21;
      this.s = var22;
      this.t = var24;
      this.u = var26;
      this.v = var27;
      this.w = com.nachofarm.runtime.c.TypeK.g(
         new TypeUpperF("Перекус для МяоХруста", 2, 12), new TypeUpperF("Обед для Юлика", 3, 18), new TypeUpperF("Пикник с Симой", 4, 24)
      );
   }

   public final String a(int var1, long var2) {
      String var5 = (String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var1));
      int var4 = this.j;
      if (var4 == var1) {
         this.j = -1;
         StringBuilder var9 = new StringBuilder();
         var9.append(var5);
         var9.append(" дома. Спасибо за прогулку!");
         return var9.toString();
      } else if (var4 >= 0) {
         return "С тобой уже гуляет котик. Сначала проводи его домой.";
      } else if (this.o[var1] > 0L) {
         StringBuilder var8 = new StringBuilder();
         var8.append(var5);
         var8.append(" в Сон-Центре.");
         return var8.toString();
      } else if (this.g[var1] > var2) {
         StringBuilder var7 = new StringBuilder();
         var7.append(var5);
         var7.append(" отдыхает после стрижки.");
         return var7.toString();
      } else {
         this.j = var1;
         StringBuilder var6 = new StringBuilder();
         var6.append(var5);
         var6.append(" гуляет с тобой. Можно заглянуть в салон за прудом.");
         return var6.toString();
      }
   }

   public final List b() {
      int[] var4 = this.m;
      int var2 = var4.length;
      int var1 = 0;

      boolean var3;
      while (true) {
         if (var1 >= var2) {
            var3 = false;
            break;
         }

         if (var4[var1] > 0) {
            var3 = true;
            break;
         }

         var1++;
      }

      TypeB var10 = new TypeB("Подружись с котиком", var3);
      boolean[] var5 = this.u;
      var2 = var5.length;
      var1 = 0;

      while (true) {
         if (var1 >= var2) {
            var3 = false;
            break;
         }

         if (var5[var1]) {
            var3 = true;
            break;
         }

         var1++;
      }

      TypeB var11 = new TypeB("Сделай портрет в фотоуголке", var3);
      if (this.e > 0) {
         var3 = true;
      } else {
         var3 = false;
      }

      return com.nachofarm.runtime.c.TypeK.g(var10, var11, new TypeB("Отдай заказ у прилавка", var3));
   }

   public final String c(long var1) {
      int var4 = this.j;
      if (var4 < 0) {
         return "Салон ждёт вас. Приходи вместе с котиком.";
      }

      int var5 = CatCatalog.catalogIndex(var4);
      int var3;
      if (this.l) {
         var3 = 2;
      } else {
         var3 = 1;
      }

      var3 = (var5 % 3 + 3) * var3;
      this.l = false;
      this.h += var3;
      long var6 = 30000;
      this.g[var4] = var1 + var6;
      this.j = -1;
      StringBuilder var8 = new StringBuilder("Готово! В корзине +");
      var8.append(var3);
      var8.append(" начос, а котик отдыхает дома.");
      return var8.toString();
   }
}
