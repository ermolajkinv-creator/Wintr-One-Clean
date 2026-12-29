package com.nachofarm.farm;

import android.app.Dialog;
import android.content.Context;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView.ScaleType;
import android.widget.LinearLayout.LayoutParams;
import com.nachofarm.runtime.n.TypeB;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;

// $VF: synthetic class
public final class TypeW implements Runnable {
   public final int a;
   public final FarmView b;

   // $VF: synthetic method
   public TypeW(FarmView var1, int var2) {
      this.a = var2;
      this.b = var1;
   }

   @Override
   public final void run() {
      switch (this.a) {
         case 0:
            FarmView var40 = this.b;
            if (var40.isAttachedToWindow()) {
               Context var24 = var40.getContext();
               com.nachofarm.runtime.k.TypeC.b(var24, "getContext(...)");
               TypeV var33 = new TypeV(var40, 2);
               TypeU var50 = new TypeU(var24, var40.a, var33);
               TypeP var46 = new TypeP(var24, "Лавка фермы", null, true, 4);
               var46.c(var50.h);
               LinearLayout var34 = new LinearLayout(var24);
               var34.setOrientation(1);
               var34.setBackground(var50.d(var50.g));
               var34.setPadding(var50.b(16), var50.b(10), var50.b(16), var50.b(10));
               int var2 = var50.d;
               var34.addView(var50.e("Продажа начос", 19, var2, true));
               var34.addView(var50.j);
               Button var25 = var50.k;
               var25.setOnClickListener(new TypeT(0, var50));
               var34.addView(var25);
               var46.c(var34);
               Iterator var52 = TypeUpperG.d.iterator();

               while (true) {
                  com.nachofarm.runtime.c.TypeC var26 = (com.nachofarm.runtime.c.TypeC)var52;
                  boolean var19 = var26.hasNext();
                  int var18 = var50.e;
                  if (!var19) {
                     TextView var31 = var50.i;
                     var31.setAccessibilityLiveRegion(1);
                     var31.setPadding(var50.b(16), var50.b(8), var50.b(16), var50.b(8));
                     var31.setBackgroundColor(var18);
                     var31.setVisibility(8);
                     var46.d.addView(var31, new LayoutParams(-1, -2));
                     var50.c();
                     var40.u0 = var46.l();
                     break;
                  }

                  TypeUpperG var14 = (TypeUpperG)var26.next();
                  String var15 = com.nachofarm.runtime.q.TypeJ.j(var14.a);
                  String var35 = com.nachofarm.runtime.q.TypeJ.h(var14.a);
                  String var27 = var35;
                  if (var35.length() > 0) {
                     StringBuilder var28 = new StringBuilder();
                     String var16 = String.valueOf(var35.charAt(0));
                     if (var16 == null) {
                        NullPointerException var30 = new NullPointerException("null cannot be cast to non-null type java.lang.String");
                        com.nachofarm.runtime.k.TypeC.d(var30);
                        throw var30;
                     }

                     var16 = var16.toUpperCase(Locale.ROOT);
                     com.nachofarm.runtime.k.TypeC.b(var16, "toUpperCase(...)");
                     var28.append((Object)var16);
                     String var36 = var35.substring(1);
                     com.nachofarm.runtime.k.TypeC.b(var36, "substring(...)");
                     var28.append(var36);
                     var27 = var28.toString();
                  }

                  LinearLayout var37 = new LinearLayout(var50.a);
                  var37.setOrientation(1);
                  var37.setBackground(var50.d(var18));
                  var37.setPadding(var50.b(16), var50.b(10), var50.b(16), var50.b(10));
                  var37.addView(var50.e(var15, 18, var2, true));
                  var37.addView(var50.e(var27, 14, var2, false));
                  Button var29 = var50.a("", var50.f);
                  var50.l.put(var14, var29);
                  var29.setOnClickListener(new TypeK(var50, var14, 3));
                  var37.addView(var29);
                  var46.c(var37);
               }
            }

            return;
         case 1:
            FarmView var22 = this.b;
            if (var22.isAttachedToWindow()) {
               Dialog var39 = new Dialog(var22.getContext(), 16974402);
               FrameLayout var32 = new FrameLayout(var22.getContext());
               ImageView var43 = new ImageView(var22.getContext());
               var43.setImageResource(dev.wintr.suite.R.drawable.last_summer);
               var43.setScaleType(ScaleType.CENTER_CROP);
               var32.addView(var43, new android.widget.FrameLayout.LayoutParams(-1, -1));
               TextView var44 = new TextView(var22.getContext());
               var44.setText("Последний день лета…");
               var44.setTextSize(30.0F);
               var44.setTypeface(var22.R);
               var44.setTextColor(var22.P);
               var44.setGravity(17);
               var44.setBackgroundColor(-1339741661);
               var44.setPadding(12, 12, 12, 12);
               var32.addView(var44, new android.widget.FrameLayout.LayoutParams(-1, -2, 80));
               Button var45 = new Button(var22.getContext());
               var45.setText("На ферму");
               var45.setAllCaps(false);
               var45.setOnClickListener(new TypeT(1, var39));
               var32.addView(var45, new android.widget.FrameLayout.LayoutParams(-2, -2, 8388661));
               var39.setContentView(var32);
               var22.u0 = var39;
               var39.show();
               Window var23 = var39.getWindow();
               if (var23 != null) {
                  var23.setLayout(-1, -1);
               }
            }

            return;
         default:
            FarmView var9 = this.b;
            if (var9.isAttachedToWindow()) {
               long var6 = System.currentTimeMillis();
               FarmState var11 = var9.a;
               com.nachofarm.runtime.n.TypeA var10 = new com.nachofarm.runtime.n.TypeC(0, var11.o.length - 1, 1);
               ArrayList var8 = new ArrayList();
               Iterator var12 = var10.iterator();

               while (true) {
                  TypeB var13 = (TypeB)var12;
                  boolean var3 = var13.c;
                  long[] var38 = var11.o;
                  if (!var3) {
                     int var1 = var11.j;
                     Context var41 = var9.getContext();
                     com.nachofarm.runtime.k.TypeC.b(var41, "getContext(...)");
                     StringBuilder var47 = new StringBuilder("Лежанок занято: ");
                     var47.append(var8.size());
                     TypeP var42 = new TypeP(var41, "Сон-Центр", var47.toString(), false, 8);
                     if (var1 >= 0) {
                        StringBuilder var48 = new StringBuilder();
                        var48.append((String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var1)));
                        var48.append(" · отдых 30 с");
                        var42.a("Уложить спать", var48.toString(), true, new TypeX(var9, var1, 0));
                     } else if (var8.isEmpty()) {
                        var42.k("Пока все лежанки свободны. Приведи котика, чтобы он поспал.");
                     }

                     var12 = var8.iterator();

                     while (var12.hasNext()) {
                        var1 = ((Number)var12.next()).intValue();
                        long var4 = FarmView.t(var38[var1] - var6);
                        String var21;
                        if (var4 > 0L) {
                           StringBuilder var20 = new StringBuilder("Спит ещё ");
                           var20.append(var4);
                           var20.append(" с");
                           var21 = var20.toString();
                        } else {
                           var21 = "Выспался · можно забрать";
                        }

                        TypeP.b(var42, FarmView.s(var1), var21, false, new TypeX(var9, var1, 1), 4);
                     }

                     var9.u0 = var42.l();
                     break;
                  }

                  Object var51 = var13.next();
                  if (var38[((Number)var51).intValue()] > 0L) {
                     var8.add(var51);
                  }
               }
            }
      }
   }
}
