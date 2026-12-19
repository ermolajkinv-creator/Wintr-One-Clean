package com.nachofarm.farm;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build.VERSION;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.View.AccessibilityDelegate;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.LinearLayout.LayoutParams;

public final class TypeP {
   public final Context a;
   public final Dialog b;
   public final LinearLayout c;
   public final LinearLayout d;
   public final LinearLayout e;

   public TypeP(Context var1, String var2, String var3, boolean var4, int var5) {
      if ((var5 & 4) != 0) {
         var3 = null;
      }

      if ((var5 & 8) != 0) {
         var4 = false;
      }

      com.nachofarm.runtime.k.TypeC.c(var1, "context");
      com.nachofarm.runtime.k.TypeC.c(var2, "title");
      this.a = var1;
      Dialog var7 = new Dialog(var1, 16974401);
      this.b = var7;
      LinearLayout var6 = this.e();
      this.c = var6;
      LinearLayout var9 = this.e();
      this.d = var9;
      LinearLayout var8 = this.e();
      GradientDrawable var10 = new GradientDrawable();
      var10.setColor(-1818);
      var10.setCornerRadius(this.h(22));
      var8.setBackground(var10);
      var8.setClipToOutline(true);
      var8.setElevation(this.h(12));
      var8.setClickable(true);
      this.e = var8;
      TypeO var16 = new TypeO(this, var4, var1);
      var7.requestWindowFeature(1);
      var16.setOnClickListener(new TypeJ(this, 0));
      LinearLayout var11 = new LinearLayout(var1);
      var11.setGravity(16);
      var11.setPadding(this.h(18), this.h(8), this.h(8), this.h(8));
      var11.setBackgroundColor(-14335435);
      LinearLayout var12 = this.e();
      TextView var14 = this.i(var2, 23, -3370, true);
      var14.setTypeface(Typeface.create("serif", 1));
      if (VERSION.SDK_INT >= 28) {
         TypeC.b(var14);
      }

      var12.addView(var14);
      if (var3 != null) {
         var12.addView(j(this, var3, 13, -2431026, 8));
      }

      var11.addView(var12, new LayoutParams(0, -2, 1.0F));
      Button var15 = this.d("×", -14335435, -3370);
      var15.setContentDescription("Закрыть меню");
      var15.setTextSize(26.0F);
      var15.setPadding(0, 0, 0, 0);
      var15.setOnClickListener(new TypeJ(this, 1));
      var11.addView(var15, new LayoutParams(this.h(48), this.h(48)));
      var8.addView(var11);
      var6.setPadding(this.h(16), this.h(12), this.h(16), this.h(12));
      ScrollView var13 = new ScrollView(var1);
      var13.addView(var6);
      var13.setFillViewport(false);
      var8.addView(var13, new LayoutParams(-1, -2, 1.0F));
      var8.addView(var9);
      var16.addView(var8, new android.widget.FrameLayout.LayoutParams(-1, -2, 17));
      var7.setContentView(var16);
   }

   // $VF: synthetic method
   public static void b(TypeP var0, String var1, String var2, boolean var3, com.nachofarm.runtime.j.TypeA var4, int var5) {
      if ((var5 & 2) != 0) {
         var2 = null;
      }

      if ((var5 & 4) != 0) {
         var3 = false;
      }

      var0.a(var1, var2, var3, var4);
   }

   // $VF: synthetic method
   public static void g(TypeP var0, String var1, String var2, com.nachofarm.runtime.j.TypeA var3, int var4) {
      if ((var4 & 2) != 0) {
         var2 = "Закрыть";
      }

      var0.f(var1, var2, new TypeL(0), var3);
   }

   // $VF: synthetic method
   public static TextView j(TypeP var0, String var1, int var2, int var3, int var4) {
      if ((var4 & 4) != 0) {
         var3 = -14335435;
      }

      return var0.i(var1, var2, var3, false);
   }

   public final void a(String var1, String var2, boolean var3, com.nachofarm.runtime.j.TypeA var4) {
      com.nachofarm.runtime.k.TypeC.c(var1, "title");
      LinearLayout var7 = new LinearLayout(this.a);
      var7.setGravity(16);
      var7.setMinimumHeight(this.h(48));
      var7.setPadding(this.h(12), this.h(7), this.h(12), this.h(7));
      int var5;
      if (var3) {
         var5 = -13197;
      } else {
         var5 = -1839665;
      }

      ColorStateList var6 = ColorStateList.valueOf(641685317);
      GradientDrawable var8 = new GradientDrawable();
      var8.setColor(var5);
      var8.setCornerRadius(this.h(13));
      var7.setBackground(new RippleDrawable(var6, var8, null));
      var7.setFocusable(true);
      String var11;
      if (var2 == null) {
         var11 = var1;
      } else {
         StringBuilder var12 = new StringBuilder();
         var12.append(var1);
         var12.append(". ");
         var12.append(var2);
         var11 = var12.toString();
      }

      var7.setContentDescription(var11);
      var7.setAccessibilityDelegate(new TypeN());
      var7.setOnClickListener(new TypeK(this, var4, 0));
      LinearLayout var10 = this.e();
      var10.addView(this.i(var1, 15, -14335435, true));
      if (var2 != null) {
         var10.addView(j(this, var2, 13, -12099763, 8));
      }

      var10.setImportantForAccessibility(4);
      var7.addView(var10, new LayoutParams(0, -2, 1.0F));
      TextView var9 = j(this, "›", 22, -12099763, 8);
      var9.setImportantForAccessibility(2);
      var7.addView(var9);
      this.c(var7);
   }

   public final void c(View var1) {
      int var2;
      label21: {
         com.nachofarm.runtime.k.TypeC.c(var1, "view");
         android.view.ViewGroup.LayoutParams var3 = var1.getLayoutParams();
         if (var3 != null) {
            Integer var5 = var3.height;
            if (var5.intValue() <= 0) {
               var5 = null;
            }

            if (var5 != null) {
               var2 = var5;
               break label21;
            }
         }

         var2 = -2;
      }

      LinearLayout var6 = this.c;
      LayoutParams var4 = new LayoutParams(-1, var2);
      if (var6.getChildCount() > 0) {
         var4.topMargin = this.h(7);
      }

      var6.addView(var1, var4);
   }

   public final Button d(String var1, int var2, int var3) {
      Button var4 = new Button(this.a);
      var4.setText(var1);
      var4.setAllCaps(false);
      var4.setTextSize(14.0F);
      var4.setTextColor(var3);
      ColorStateList var6 = ColorStateList.valueOf(641685317);
      GradientDrawable var5 = new GradientDrawable();
      var5.setColor(var2);
      var5.setCornerRadius(this.h(13));
      var4.setBackground(new RippleDrawable(var6, var5, null));
      var4.setMinHeight(this.h(48));
      var4.setMinimumHeight(this.h(48));
      var4.setPadding(this.h(6), this.h(4), this.h(6), this.h(4));
      return var4;
   }

   public final LinearLayout e() {
      LinearLayout var1 = new LinearLayout(this.a);
      var1.setOrientation(1);
      return var1;
   }

   public final void f(String var1, String var2, com.nachofarm.runtime.j.TypeA var3, com.nachofarm.runtime.j.TypeA var4) {
      com.nachofarm.runtime.k.TypeC.c(var2, "secondary");
      com.nachofarm.runtime.k.TypeC.c(var3, "onSecondary");
      LinearLayout var5 = new LinearLayout(this.a);
      var5.setPadding(this.h(16), this.h(2), this.h(16), this.h(12));
      Button var7 = this.d(var2, -1839665, -14335435);
      var7.setOnClickListener(new TypeK(this, var3, 1));
      var5.addView(var7, new LayoutParams(0, -2, 1.0F));
      Button var6 = this.d(var1, -13197, -14335435);
      var6.setOnClickListener(new TypeK(this, var4, 2));
      LayoutParams var8 = new LayoutParams(0, -2, 1.0F);
      var8.setMarginStart(this.h(8));
      var5.addView(var6, var8);
      this.d.addView(var5);
   }

   public final int h(int var1) {
      return (int)(var1 * this.a.getResources().getDisplayMetrics().density + 0.5F);
   }

   public final TextView i(String var1, int var2, int var3, boolean var4) {
      TextView var5 = new TextView(this.a);
      var5.setText(var1);
      var5.setTextSize(var2);
      var5.setTextColor(var3);
      if (var4) {
         var5.setTypeface(var5.getTypeface(), 1);
      }

      return var5;
   }

   public final void k(String var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "text");
      TextView var3 = j(this, var1, 16, 0, 12);
      var3.setLineSpacing(this.h(4), 1.0F);
      var3.setPadding(this.h(13), this.h(10), this.h(13), this.h(10));
      GradientDrawable var2 = new GradientDrawable();
      var2.setColor(-726839);
      var2.setCornerRadius(this.h(12));
      var3.setBackground(var2);
      this.c(var3);
   }

   public final Dialog l() {
      Dialog var1 = this.b;
      Window var2 = var1.getWindow();
      if (var2 != null) {
         var2.setBackgroundDrawable(new ColorDrawable(0));
         var2.addFlags(1026);
         var2.setDimAmount(0.38F);
         var2.getDecorView().setSystemUiVisibility(4102);
         var1.show();
         var2.setLayout(-1, -1);
         if (VERSION.SDK_INT >= 30) {
            WindowInsetsController var3 = TypeD.b(var2);
            if (var3 != null) {
               TypeD.c(var3);
               TypeD.d(var3, TypeD.a());
            }
         }

         return var1;
      } else {
         throw new IllegalStateException("Required value was null.");
      }
   }
}
