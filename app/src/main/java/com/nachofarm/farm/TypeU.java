package com.nachofarm.farm;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.Map.Entry;

public final class TypeU {
   public final Context a;
   public final FarmState b;
   public final TypeV c;
   public final int d;
   public final int e;
   public final int f;
   public final int g;
   public final TextView h;
   public final TextView i;
   public final TextView j;
   public final Button k;
   public final LinkedHashMap<TypeUpperG, Button> l;

   public TypeU(Context var1, FarmState var2, TypeV var3) {
      com.nachofarm.runtime.k.TypeC.c(var2, "farm");
      this.a = var1;
      this.b = var2;
      this.c = var3;
      int var5 = Color.rgb(37, 66, 53);
      this.d = var5;
      this.e = Color.rgb(250, 239, 211);
      int var4 = Color.rgb(255, 207, 107);
      this.f = var4;
      this.g = Color.rgb(218, 233, 208);
      this.h = this.e("", 15, var5, true);
      this.i = this.e("", 14, var5, true);
      this.j = this.e("", 14, var5, false);
      this.k = this.a("Продать все", var4);
      this.l = new LinkedHashMap();
   }

   public final Button a(String var1, int var2) {
      Button var4 = new Button(this.a);
      var4.setText(var1);
      var4.setTextSize(13.0F);
      var4.setAllCaps(false);
      var4.setTextColor(this.d);
      var4.setBackground(this.d(var2));
      int[] var6 = new int[]{16842910};
      int[] var5 = new int[0];
      int var3 = Color.rgb(225, 221, 198);
      var4.setBackgroundTintList(new ColorStateList(new int[][]{var6, var5}, new int[]{var2, var3}));
      var4.setMinimumHeight(this.b(48));
      var4.setMinHeight(this.b(48));
      var4.setPadding(this.b(12), this.b(4), this.b(12), this.b(4));
      return var4;
   }

   public final int b(int var1) {
      return (int)(var1 * this.a.getResources().getDisplayMetrics().density + 0.5F);
   }

   public final void c() {
      TextView var4 = this.h;
      StringBuilder var6 = new StringBuilder("Монеты  ");
      FarmState var5 = this.b;
      var6.append(var5.d);
      var4.setText(var6.toString());
      TextView var20 = this.j;
      StringBuilder var13 = new StringBuilder("В запасе ");
      var13.append(var5.i);
      var13.append(" шт. · 4 монеты за штуку");
      var20.setText(var13.toString());
      Button var21 = this.k;
      String var15;
      if (var5.i > 0) {
         StringBuilder var14 = new StringBuilder("Продать за ");
         var14.append(var5.i * 4);
         var14.append(" монет");
         var15 = var14.toString();
      } else {
         var15 = "Нет начос для продажи";
      }

      var21.setText(var15);
      boolean var3;
      if (var5.i > 0) {
         var3 = true;
      } else {
         var3 = false;
      }

      var21.setEnabled(var3);

      for (Entry var7 : this.l.entrySet()) {
         int var10;
         TypeUpperG var16;
         Button var23;
         label59: {
            label58: {
               var16 = (TypeUpperG)var7.getKey();
               var23 = (Button)var7.getValue();
               var10 = var16.ordinal();
               if (var10 != 2) {
                  if (var10 != 4) {
                     break label58;
                  }

                  long[] var8 = var5.g;
                  int var2 = var8.length;

                  for (int var9 = 0; var9 < var2; var9++) {
                     if (var8[var9] > System.currentTimeMillis()) {
                        break label58;
                     }
                  }
               } else if (!var5.l) {
                  break label58;
               }

               var10 = 0;
               break label59;
            }

            var10 = 1;
         }

         int var11 = var16.b;
         if (var10 != 0 && var5.d >= var11) {
            var3 = true;
         } else {
            var3 = false;
         }

         var23.setEnabled(var3);
         String var17;
         if (var10 == 0 && var16 == TypeUpperG.c) {
            var17 = "Бонус уже куплен";
         } else if (var10 == 0) {
            var17 = "Котики уже отдохнули";
         } else if (var5.d < var11) {
            StringBuilder var18 = new StringBuilder("Цена ");
            var18.append(var11);
            var18.append(" · Не хватает ");
            var18.append(var11 - var5.d);
            var17 = var18.toString();
         } else {
            StringBuilder var19 = new StringBuilder("Купить за ");
            var19.append(var11);
            var19.append(" монет");
            var17 = var19.toString();
         }

         var23.setText(var17);
      }
   }

   public final GradientDrawable d(int var1) {
      GradientDrawable var2 = new GradientDrawable();
      var2.setCornerRadius(this.b(13));
      var2.setColor(var1);
      return var2;
   }

   public final TextView e(String var1, int var2, int var3, boolean var4) {
      TextView var5 = new TextView(this.a);
      var5.setText(var1);
      var5.setTextSize(var2);
      var5.setTextColor(var3);
      if (var4) {
         var5.setTypeface(var5.getTypeface(), 1);
      }

      return var5;
   }
}
