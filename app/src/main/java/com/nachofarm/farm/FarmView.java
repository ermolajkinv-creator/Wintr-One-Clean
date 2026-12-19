package com.nachofarm.farm;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.Paint.Align;
import android.graphics.Path.Direction;
import android.graphics.Shader.TileMode;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.ImageView.ScaleType;
import android.widget.LinearLayout.LayoutParams;
import com.nachofarm.game.FarmActivity;
import com.nachofarm.runtime.c.TypeB;
import com.nachofarm.runtime.q.TypeI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;

public final class FarmView extends View {
   public static final int A0 = 0;
   public final RectF A;
   public final RectF B;
   public final RectF C;
   public final RectF D;
   public final RectF E;
   public final ArrayList F;
   public final ArrayList G;
   public final ArrayList H;
   public final com.nachofarm.runtime.c.TypeH I;
   public final Paint J;
   public final com.nachofarm.runtime.l.TypeF K;
   public final ArrayList L;
   public final int M;
   public final int N;
   public final int O;
   public final int P;
   public final int Q;
   public final Typeface R;
   public final Typeface S;
   public float T;
   public float U;
   public float V;
   public float W;
   public final FarmState a;
   public TypeUpperC a0;
   public final TypeH b;
   public long b0;
   public final TypeF c;
   public boolean c0;
   public final ArrayList d;
   public float d0;
   public final TypeUpperC e;
   public float e0;
   public final TypeUpperC f;
   public float f0;
   public final float g;
   public float g0;
   public final ArrayList h;
   public float h0;
   public final ArrayList i;
   public LinearGradient i0;
   public final Paint j;
   public LinearGradient j0;
   public final RectF k;
   public String k0;
   public final float l;
   public long l0;
   public final float m;
   public float m0;
   public final List<RectF> n;
   public float n0;
   public final ArrayList<TypeUpperC> o;
   public long o0;
   public final float p;
   public long p0;
   public final float q;
   public float q0;
   public final float r;
   public float r0;
   public final TypeUpperC s;
   public float s0;
   public final TypeUpperC t;
   public final com.nachofarm.runtime.c.TypeH t0;
   public final TypeUpperC u;
   public Dialog u0;
   public final TypeUpperC v;
   public boolean v0;
   public final TypeUpperC w;
   public TypeA w0;
   public final TypeUpperC x;
   public long x0;
   public final TypeUpperC y;
   public float y0;
   public final TypeUpperC z;
   public float z0;

   public FarmView(FarmActivity var1, FarmState var2, TypeH var3, TypeF var4) {
      super(var1);
      this.a = var2;
      this.b = var3;
      this.c = var4;
      ArrayList var18 = new ArrayList(6);
      byte var10 = 0;

      for (int var9 = 0; var9 < 6; var9++) {
         float var6 = var9 % 3 * 140.0F + 80.0F;
         float var5 = var9 / 3 * 119.0F + 157.0F;
         var18.add(new TypeUpperC(new RectF(var6, var5, 116 + var6, 90 + var5), var6 + 58, var5 + 100, TypeUpperD.a, var9));
      }

      this.d = var18;
      this.e = new TypeUpperC(new RectF(540.0F, 103.0F, 711.0F, 269.0F), 625.0F, 274.0F, TypeUpperD.b, 0);
      this.f = new TypeUpperC(new RectF(738.0F, 109.0F, 900.0F, 269.0F), 817.0F, 274.0F, TypeUpperD.c, 0);
      this.g = 3600.0F;
      ArrayList<Bitmap> sprites = new ArrayList<>(CatCatalog.CATS.size());
      for (CatCatalog.Cat cat : CatCatalog.CATS) {
         sprites.add(BitmapFactory.decodeResource(getResources(), cat.sprite));
      }
      this.h = sprites;
      List var34 = com.nachofarm.runtime.c.TypeK.g(dev.wintr.suite.R.drawable.myao_side, dev.wintr.suite.R.drawable.yulik_side, dev.wintr.suite.R.drawable.sima_side);
      ArrayList var20 = new ArrayList(com.nachofarm.runtime.c.TypeL.h(var34));
      Iterator var35 = var34.iterator();

      while (var35.hasNext()) {
         int var78 = ((Number)var35.next()).intValue();
         var20.add(BitmapFactory.decodeResource(this.getResources(), var78));
      }

      this.i = var20;
      this.j = new Paint(3);
      RectF var21 = new RectF(1050.0F, 58.0F, 1370.0F, 378.0F);
      this.k = var21;
      float var63 = var21.centerX();
      this.l = var63;
      this.m = 28.0F;
      float var7 = var21.left;
      float var60 = 3;
      float var8 = var21.top;
      RectF var36 = new RectF(var7 - var60, var8 - var60, var21.right + var60, var8 + var60);
      var7 = var21.left;
      RectF var13 = new RectF(var7 - var60, var21.top, var7 + var60, var21.bottom);
      var7 = var21.right;
      RectF var55 = new RectF(var7 - var60, var21.top, var7 + var60, var21.bottom);
      var7 = var21.left;
      var8 = var21.bottom;
      RectF var47 = new RectF(var7 - var60, var8 - var60, var63 - 28.0F, var8 + var60);
      var7 = var21.bottom;
      this.n = com.nachofarm.runtime.c.TypeK.g(var36, var13, var55, var47, new RectF(var63 + 28.0F, var7 - var60, var21.right + var60, var7 + var60));
      Iterable var37 = TypeB.e(0, 36);
      com.nachofarm.runtime.k.TypeC.c(var37, "<this>");
      ArrayList var38;
      if (var37 instanceof Collection) {
         var38 = new ArrayList((Collection)var37);
      } else {
         ArrayList var22 = new ArrayList();
         Iterator var56 = var37.iterator();

         while (true) {
            com.nachofarm.runtime.n.TypeB var48 = (com.nachofarm.runtime.n.TypeB)var56;
            var38 = var22;
            if (!var48.c) {
               break;
            }

            var22.add(var48.next());
         }
      }

      Collections.shuffle(var38);
      int var12 = CatCatalog.TOTAL_CATS;
      if (var12 < 0) {
         StringBuilder var31 = new StringBuilder("Requested element count ");
         var31.append(var12);
         var31.append(" is less than zero.");
         throw new IllegalArgumentException(var31.toString().toString());
      }

      List var23 = com.nachofarm.runtime.c.TypeR.a;
      if (var12 != 0) {
         if (var12 >= var38.size()) {
            int var79 = var38.size();
            if (var79 != 0) {
               if (var79 != 1) {
                  var23 = new ArrayList(var38);
               } else {
                  var23 = Collections.singletonList(var38.get(0));
                  com.nachofarm.runtime.k.TypeC.b(var23, "singletonList(...)");
               }
            }
         } else if (var12 == 1) {
            if (var38.isEmpty()) {
               throw new NoSuchElementException("List is empty.");
            }

            var23 = Collections.singletonList(var38.get(0));
            com.nachofarm.runtime.k.TypeC.b(var23, "singletonList(...)");
         } else {
            ArrayList var49 = new ArrayList(var12);
            Iterator var39 = var38.iterator();
            int var80 = 0;

            while (var39.hasNext()) {
               var49.add(var39.next());
               int var11 = var80 + 1;
               var80 = var11;
               if (var11 == var12) {
                  break;
               }
            }

            var80 = var49.size();
            if (var80 != 0) {
               if (var80 != 1) {
                  var23 = var49;
               } else {
                  var23 = Collections.singletonList(var49.get(0));
                  com.nachofarm.runtime.k.TypeC.b(var23, "singletonList(...)");
               }
            }
         }
      }

      ArrayList var40 = new ArrayList(com.nachofarm.runtime.c.TypeL.h(var23));
      Iterator var24 = var23.iterator();

      for (int var82 = 0; var24.hasNext(); var82++) {
         Object var50 = var24.next();
         if (var82 < 0) {
            throw new ArithmeticException("Index overflow has happened.");
         }

         int var85 = ((Number)var50).intValue();
         var63 = this.k.left;
         var7 = var85 % 6;
         com.nachofarm.runtime.l.TypeE.a.getClass();
         com.nachofarm.runtime.l.TypeA var51 = com.nachofarm.runtime.l.TypeE.b;
         var63 = var7 * 48.0F + (var63 + 41.0F) + var51.d();
         var7 = this.k.top;
         var8 = var85 / 6 * 46.0F + (var7 + 58.0F) + var51.d();
         var7 = 20;
         var40.add(new TypeUpperC(new RectF(var63 - var7, var8 - 35, var63 + var7, var8 + var60), var63, var8 + 8, TypeUpperD.d, var82));
      }

      this.o = var40;
      this.p = 1200.0F;
      this.q = 940.0F;
      this.r = 20.0F;
      TypeUpperC var14 = new TypeUpperC(new RectF(2168.0F, 245.0F, 2339.0F, 375.0F), 2248.0F, 380.0F, TypeUpperD.e, 0);
      this.s = var14;
      TypeUpperC var57 = new TypeUpperC(new RectF(2348.0F, 316.0F, 2452.0F, 373.0F), 2400.0F, 386.0F, TypeUpperD.f, 0);
      this.t = var57;
      TypeUpperC var41 = new TypeUpperC(new RectF(2500.0F, 255.0F, 2665.0F, 370.0F), 2580.0F, 379.0F, TypeUpperD.g, 0);
      this.u = var41;
      TypeUpperC var52 = new TypeUpperC(new RectF(2733.0F, 305.0F, 2815.0F, 374.0F), 2774.0F, 380.0F, TypeUpperD.h, 0);
      TypeUpperC var16 = new TypeUpperC(new RectF(1670.0F, 104.0F, 1829.0F, 184.0F), 1749.0F, 191.0F, TypeUpperD.j, 0);
      this.v = var16;
      TypeUpperC var25 = new TypeUpperC(new RectF(1920.0F, 275.0F, 2080.0F, 347.0F), 2000.0F, 350.0F, TypeUpperD.k, 0);
      this.w = var25;
      TypeUpperC var86 = new TypeUpperC(new RectF(1440.0F, 153.0F, 1600.0F, 223.0F), 1520.0F, 230.0F, TypeUpperD.l, 0);
      this.x = var86;
      TypeUpperC var17 = new TypeUpperC(new RectF(2370.0F, 145.0F, 2500.0F, 226.0F), 2435.0F, 236.0F, TypeUpperD.m, 0);
      this.y = var17;
      TypeUpperC var15 = new TypeUpperC(new RectF(2550.0F, 151.0F, 2700.0F, 224.0F), 2625.0F, 236.0F, TypeUpperD.n, 0);
      this.z = var15;
      this.A = new RectF(603.0F, 73.0F, 757.0F, 111.0F);
      this.B = new RectF(45.0F, 483.0F, 230.0F, 529.0F);
      this.C = new RectF(26.0F, 17.0F, 934.0F, 70.0F);
      this.D = new RectF(170.0F, 25.0F, 289.0F, 64.0F);
      this.E = new RectF(304.0F, 25.0F, 448.0F, 64.0F);
      this.F = com.nachofarm.runtime.c.TypeJ.m(
         this.d, com.nachofarm.runtime.c.TypeK.g(this.e, this.f, var14, var57, var41, var52, var16, var25, var86, var17, var15)
      );
      ArrayList var42 = this.d;
      ArrayList var26 = new ArrayList(com.nachofarm.runtime.c.TypeL.h(var42));
      Iterator var43 = var42.iterator();

      while (var43.hasNext()) {
         var26.add(((TypeUpperC)var43.next()).a);
      }

      ArrayList var53 = com.nachofarm.runtime.c.TypeJ.m(var26, this.n);
      RectF var44 = new RectF(532.0F, 104.0F, 716.0F, 237.0F);
      RectF var27 = new RectF(733.0F, 134.0F, 901.0F, 236.0F);
      RectF var58 = this.v.a;
      RectF var59 = new RectF(var58.left, var58.top, var58.right, 165.0F);
      var13 = new RectF(1860.0F, 141.0F, 2150.0F, 276.0F);
      RectF var88 = this.s.a;
      RectF var90 = new RectF(var88.left, 245.0F, var88.right, 347.0F);
      RectF var89 = this.u.a;
      ArrayList<RectF> var45 = com.nachofarm.runtime.c.TypeJ.m(
         var53,
         com.nachofarm.runtime.c.TypeK.g(
            var44,
            var27,
            var59,
            var13,
            var90,
            new RectF(var89.left, 255.0F, var89.right, 345.0F),
            new RectF(2575.0F, 151.0F, 2675.0F, 206.0F),
            new RectF(3338.0F, 240.0F, 3412.0F, 318.0F)
         )
      );
      this.G = var45;
      ArrayList var28 = new ArrayList();

      for (RectF var46 : var45) {
         var63 = var46.left;
         var60 = 4;
         com.nachofarm.runtime.c.TypeP.i(
            var28,
            com.nachofarm.runtime.c.TypeK.g(
               new PointF(var63 - var60, var46.top - var60),
               new PointF(var46.right + var60, var46.top - var60),
               new PointF(var46.left - var60, var46.bottom + var60),
               new PointF(var46.right + var60, var46.bottom + var60)
            )
         );
      }

      this.H = var28;
      this.I = new com.nachofarm.runtime.c.TypeH();
      this.J = new Paint(1);
      com.nachofarm.runtime.l.TypeF var29 = new com.nachofarm.runtime.l.TypeF();
      var29.c = 17;
      var29.d = 0;
      var29.e = 0;
      var29.f = 0;
      var29.g = -18;
      var29.h = 17408;

      for (int var83 = 0; var83 < 64; var83++) {
         var29.c();
      }

      this.K = var29;
      ArrayList var30 = new ArrayList(905);

      for (int var84 = var10; var84 < 905; var84++) {
         var30.add(new com.nachofarm.runtime.b.TypeB(this.K.b() * this.g, this.K.b() * 540));
      }

      this.L = var30;
      this.M = -7054274;
      this.N = -11126482;
      this.O = -14335435;
      this.P = -3114;
      this.Q = -12954;
      this.R = Typeface.create("serif", 1);
      this.S = Typeface.create("sans-serif", 1);
      this.T = 488.0F;
      this.U = 401.0F;
      this.V = 488.0F;
      this.W = 401.0F;
      this.d0 = 1.0F;
      this.e0 = 1.0F;
      this.k0 = "Иди направо к загону и коснись котика, чтобы познакомиться.";
      this.l0 = SystemClock.uptimeMillis() + 11000;
      var63 = this.T;
      this.m0 = var63;
      var60 = this.U;
      this.n0 = var60;
      this.o0 = -1000L;
      this.p0 = -1000L;
      this.q0 = var63 - 30;
      this.r0 = var60 + 10;
      this.s0 = -1.0F;
      this.t0 = new com.nachofarm.runtime.c.TypeH();
      this.x0 = -1000L;
   }

   public static final boolean a(com.nachofarm.runtime.k.TypeF var0, com.nachofarm.runtime.k.TypeF var1, float var2, float var3, float var4, float var5) {
      var3 -= var2;
      boolean var7 = true;
      boolean var6 = true;
      if (var3 != 0.0F) {
         var4 = (var4 - var2) / var3;
         var2 = (var5 - var2) / var3;
         var0.a = Math.max(var0.a, Math.min(var4, var2));
         var2 = Math.min(var1.a, Math.max(var4, var2));
         var1.a = var2;
         if (var0.a <= var2) {
            var6 = var7;
         } else {
            var6 = false;
         }

         return var6;
      } else {
         if (!(var4 <= var2) || !(var2 <= var5)) {
            var6 = false;
         }

         return var6;
      }
   }

   public static String s(int var0) {
      List var2 = CatCatalog.NAMES;
      int var1 = var0 / var2.size();
      StringBuilder var3 = new StringBuilder();
      var3.append((String)var2.get(CatCatalog.catalogIndex(var0)));
      var3.append(" №");
      var3.append(var1 + 1);
      return var3.toString();
   }

   public static long t(long var0) {
      long var2 = var0;
      if (var0 < 0L) {
         var2 = 0L;
      }

      return (var2 + 999) / 1000;
   }

   public static void z(FarmView var0, Canvas var1, String var2, float var3, float var4, float var5, int var6, Typeface var7, Align var8, int var9) {
      boolean var10;
      if ((var9 & 64) != 0) {
         var10 = true;
      } else {
         var10 = false;
      }

      if ((var9 & 128) != 0) {
         var7 = var0.S;
      }

      if ((var9 & 256) != 0) {
         if (var10) {
            var8 = Align.CENTER;
         } else {
            var8 = Align.LEFT;
         }
      }

      Paint var11 = var0.J;
      var11.setColor(var6);
      var11.setTypeface(var7);
      var11.setTextSize(var5);
      var11.setTextAlign(var8);
      var1.drawText(var2, var3, var4, var11);
   }

   public final boolean A(PointF var1, TypeUpperC var2) {
      PointF var9 = new PointF(this.T, this.U);
      List var15;
      if (this.c(var9, var1)) {
         var15 = Collections.singletonList(var1);
         com.nachofarm.runtime.k.TypeC.b(var15, "singletonList(...)");
      } else {
         label108: {
            ArrayList var11 = com.nachofarm.runtime.c.TypeJ.m(com.nachofarm.runtime.c.TypeK.g(var9, var1), this.H);
            int var7 = var11.size();
            float[] var12 = new float[var7];

            for (int var6 = 0; var6 < var7; var6++) {
               var12[var6] = Float.POSITIVE_INFINITY;
            }

            var12[0] = 0.0F;
            var7 = var11.size();
            int[] var10 = new int[var7];

            for (int var26 = 0; var26 < var7; var26++) {
               var10[var26] = -1;
            }

            boolean[] var13 = new boolean[var11.size()];

            label90:
            while (true) {
               com.nachofarm.runtime.n.TypeA var31 = new com.nachofarm.runtime.n.TypeC(0, var11.size() - 1, 1);
               ArrayList var16 = new ArrayList();
               Iterator var32 = var31.iterator();

               while (true) {
                  com.nachofarm.runtime.n.TypeB var14 = (com.nachofarm.runtime.n.TypeB)var32;
                  if (!var14.c) {
                     Iterator var36 = var16.iterator();
                     Integer var17;
                     if (!var36.hasNext()) {
                        var17 = null;
                     } else {
                        var17 = (Integer)var36.next();
                        if (var36.hasNext()) {
                           float var3 = var12[var17.intValue()];

                           while (true) {
                              Object var33 = var36.next();
                              float var5 = var12[((Number)var33).intValue()];
                              float var4 = var3;
                              if (Float.compare(var3, var5) > 0) {
                                 var17 = (Integer)var33;
                                 var4 = var5;
                              }

                              if (!var36.hasNext()) {
                                 break;
                              }

                              var3 = var4;
                           }
                        }
                     }

                     if (var17 == null) {
                        break label90;
                     }

                     var7 = var17;
                     float var23 = var12[var7];
                     if (Float.isInfinite(var23) || Float.isNaN(var23)) {
                        break label90;
                     }

                     if (var7 == 1) {
                        ArrayList var20 = new ArrayList();

                        for (int var28 = 1; var28 != 0; var28 = var10[var28]) {
                           var20.add(var11.get(var28));
                        }

                        var15 = new com.nachofarm.runtime.c.TypeV(var20);
                        break label108;
                     }

                     var13[var7] = true;
                     int var8 = var11.size();

                     for (int var27 = 0; var27 < var8; var27++) {
                        if (!var13[var27]) {
                           var9 = (PointF)var11.get(var7);
                           PointF var19 = (PointF)var11.get(var27);
                           var23 = (float)Math.hypot(var9.x - var19.x, var9.y - var19.y);
                           var23 = var12[var7] + var23;
                           if (var23 < var12[var27] && this.c(var9, var19)) {
                              var12[var27] = var23;
                              var10[var27] = var7;
                           }
                        }
                     }
                     break;
                  }

                  Object var35 = var14.next();
                  if (!var13[((Number)var35).intValue()]) {
                     var16.add(var35);
                  }
               }
            }

            var15 = null;
         }
      }

      if (var15 == null) {
         return false;
      }

      this.a0 = var2;
      com.nachofarm.runtime.c.TypeH var22 = this.I;
      var22.clear();
      var22.addAll(var15);
      var1 = (PointF)var22.k();
      this.V = var1.x;
      this.W = var1.y;
      this.invalidate();
      return true;
   }

   public final void b(Canvas var1, float var2, float var3, float var4, float var5, float var6, int var7) {
      Paint var8 = this.J;
      var8.setColor(var7);
      var1.drawRoundRect(var2, var3, var4, var5, var6, var6, var8);
   }

   public final boolean c(PointF var1, PointF var2) {
      ArrayList var5 = this.G;
      boolean var3 = var5 instanceof Collection;
      boolean var4 = true;
      if (var3 && var5.isEmpty()) {
         var3 = var4;
      } else {
         Iterator var6 = var5.iterator();

         while (true) {
            var3 = var4;
            if (!var6.hasNext()) {
               break;
            }

            RectF var7 = (RectF)var6.next();
            com.nachofarm.runtime.k.TypeF var8 = new com.nachofarm.runtime.k.TypeF();
            com.nachofarm.runtime.k.TypeF var10 = new com.nachofarm.runtime.k.TypeF();
            var10.a = 1.0F;
            if (a(var8, var10, var1.x, var2.x, var7.left, var7.right)
               && a(var8, var10, var1.y, var2.y, var7.top, var7.bottom)) {
               var3 = false;
               break;
            }
         }
      }

      return var3;
   }

   public final void d(Canvas var1, long var2) {
      FarmState var7 = this.a;
      int var4 = var7.e;
      List var6 = var7.w;
      TypeUpperF var10 = (TypeUpperF)var6.get(var4 % var6.size());
      String var12;
      if (var7.j >= 0) {
         StringBuilder var11 = new StringBuilder();
         var11.append((String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var7.j)));
         var11.append(" гуляет с тобой");
         var12 = var11.toString();
      } else if (var7.h > 0) {
         StringBuilder var13 = new StringBuilder("В корзине у салона ");
         var13.append(var7.h);
         var13.append(" начос");
         var12 = var13.toString();
      } else {
         var4 = var7.c;
         int var5 = var7.i;
         if (var4 + var5 >= var10.b) {
            StringBuilder var8 = new StringBuilder("Заказ готов к сдаче · +");
            var8.append(var10.c);
            var8.append(" монет");
            var12 = var8.toString();
         } else if (var5 > 0) {
            var12 = "Начос можно продать в лавке или отдать в заказ";
         } else {
            StringBuilder var16 = new StringBuilder("Позови котика · Початки ");
            var16.append(var7.b);
            var16.append(" · Порции для заказов ");
            var16.append(var7.c + var7.i);
            var16.append('/');
            var16.append(var10.b);
            var12 = var16.toString();
         }
      }

      z(this, var1, var12, 480.0F, 513.0F, 16.0F, this.O, null, null, 448);
      if (var7.j >= 0) {
         RectF var14 = this.B;
         this.b(var1, var14.left, var14.top, var14.right, var14.bottom, 13.0F, this.P);
         z(this, var1, "♥  Мой спутник", var14.centerX(), 512.0F, 16.0F, this.O, null, null, 448);
      }

      this.b(var1, 740.0F, 501.0F, 911.0F, 509.0F, 4.0F, -11568815);
      StringBuilder var15 = new StringBuilder("Рыбки ");
      var15.append(var7.q);
      var15.append("  ·  Яблоки ");
      var15.append(var7.r);
      z(this, var1, var15.toString(), 825.0F, 531.0F, 12.0F, this.O, null, null, 448);
      this.p(var1, this.T / this.g * 171 + 740.0F, 505.0F, 6.0F, 6.0F, this.Q);
      if (var2 < this.l0) {
         this.q(var1, 480.0F, 457.0F, 540.0F, this.k0, this.P, 17.0F);
      }
   }

   public final void e(Canvas var1) {
      this.b(var1, 557.0F, 157.0F, 695.0F, 236.0F, 8.0F, -994407);
      this.r(var1, -5089468, 537.0F, 164.0F, 565.0F, 113.0F, 683.0F, 113.0F, 714.0F, 164.0F);
      this.b(var1, 539.0F, 159.0F, 711.0F, 170.0F, 4.0F, -7191498);
      this.b(var1, 605.0F, 180.0F, 647.0F, 237.0F, 7.0F, -5344950);
      int var3 = 0;
      Iterator var6 = com.nachofarm.runtime.c.TypeK.g(572.0F, 655.0F).iterator();

      while (var6.hasNext()) {
         float var2 = ((Number)var6.next()).floatValue();
         this.b(var1, var2, 183.0F, var2 + 26, 207.0F, 4.0F, -9724523);
      }

      this.q(var1, 625.0F, 250.0F, 154.0F, "Кухня · 3 початка", this.Q, 14.0F);
      this.b(var1, 752.0F, 152.0F, 881.0F, 235.0F, 7.0F, -3171226);
      this.b(var1, 738.0F, 139.0F, 895.0F, 176.0F, 7.0F, -12224150);

      while (var3 < 4) {
         float var8 = var3 * 37;
         this.b(var1, var8 + 750.0F, 140.0F, var8 + 769.0F, 175.0F, 4.0F, -3218772);
         var3++;
      }

      this.b(var1, 750.0F, 205.0F, 882.0F, 219.0F, 4.0F, this.N);
      this.p(var1, 816.0F, 205.0F, 17.0F, 5.0F, this.P);
      var3 = this.Q;
      this.r(var1, var3, 803.0F, 202.0F, 816.0F, 190.0F, 825.0F, 202.0F);
      FarmState var7 = this.a;
      int var4 = var7.e;
      List var11 = var7.w;
      TypeUpperF var12 = (TypeUpperF)var11.get(var4 % var11.size());
      int var5 = Math.min(var7.c + var7.i, var12.b);
      StringBuilder var14 = new StringBuilder("Отдать заказ · ");
      var14.append(var5);
      var14.append('/');
      var4 = var12.b;
      var14.append(var4);
      String var13 = var14.toString();
      if (var5 != var4) {
         var3 = this.P;
      }

      this.q(var1, 817.0F, 250.0F, 149.0F, var13, var3, 13.0F);
   }

   public final void f(Canvas var1, long var2) {
      float var4 = (float)(var2 - this.x0) / 850.0F;
      if (!(var4 >= 1.0F)) {
         if (this.w0 == TypeA.d) {
            float var5 = (float)Math.abs(Math.sin(var4 * Math.PI * 3));
            float var6 = 27;
            float var7 = this.y0;
            var7 = 36 * var4 + var7;
            var5 = this.z0 - 9 - var5 * var6;
            if (this.v0) {
               this.p(var1, var7, var5, 11.0F, 11.0F, this.Q);
               var1.save();
               Path var8 = new Path();
               var8.addCircle(var7, var5, 11.0F, Direction.CW);
               var1.clipPath(var8);
               var1.rotate(210.0F * var4, var7, var5);
               Paint var13 = this.J;
               var13.setColor(-14398815);
               var1.drawArc(var7 - 17, var5 - 12, var7 + 2, var5 + 18, 270.0F, 170.0F, true, var13);
               var1.drawArc(var7 - 3, var5 - 20, var7 + 16, var5 + 10, 72.0F, 135.0F, true, var13);
               var1.restore();
            } else {
               this.p(var1, var7, var5, 8.0F, 8.0F, this.Q);
            }
         }

         float var10 = this.y0;
         float var11 = 9;
         z(this, var1, "♥", var11 * var4 + (var10 - var11), this.z0 - 53 - 25 * var4, 22.0F, -22884, null, null, 448);
      }
   }

   public final void g(Canvas var1, int var2, float var3, float var4, float var5, boolean var6, float var7) {
      ArrayList var9;
      label11: {
         var2 = CatCatalog.catalogIndex(var2);
         if (var6) {
            var9 = this.i;
            if (var2 < var9.size()) {
               break label11;
            }
         }

         var9 = this.h;
      }

      Bitmap var11 = (Bitmap)var9.get(var2);
      float var8 = var11.getWidth() * var5 / var11.getHeight() / 2;
      var1.save();
      var1.translate(var3, var4);
      var1.scale(-var7, 1.0F);
      var1.drawBitmap(var11, null, new RectF(-var8, -var5, var8, 0.0F), this.j);
      var1.restore();
   }

   public final void h(Canvas var1, long var2) {
      float var4 = (float)(var2 - this.p0) / 700.0F;
      if (var4 < 1.0F) {
         for (int var12 = 0; var12 < 5; var12++) {
            float var5 = 1050;
            float var6 = this.p;
            var6 = (var12 * 7 + 135) * var4 + (var6 + var5);
            float var9 = 343 - this.r * var4 - (var12 * 8 + 60) * (float)Math.sin(var4 * Math.PI);
            float var7 = 7;
            float var8 = 5 + var9;
            var5 = 1;
            this.r(var1, this.Q, var6 - var7, var8, var5 + var6, var9 - var7, var6 + var7, var8);
         }
      }

      float var10 = (float)(var2 - this.o0) / 450.0F;
      if (!(var10 >= 1.0F)) {
         for (int var21 = -1; var21 < 2; var21++) {
            var4 = this.m0;
            float var18 = var21;
            float var17 = 7;
            float var19 = 13;
            float var15 = this.n0;
            float var11 = 16;
            float var20 = (1 - var10) * 3.0F;
            this.p(var1, (var19 * var10 + var17) * var18 + var4, var15 - var11 * var10, var20, var20, this.Q);
         }
      }
   }

   public final void i(Canvas var1) {
      byte var9 = 0;
      float var5 = this.o();
      float var6 = this.h0;
      float var3 = 2;
      float var4 = this.s.a.left;
      float var2 = 20;
      if (var6 * var3 + 960.0F + var5 > var4 - var2 && this.o() < this.t.a.right + var2) {
         var1.save();
         var1.translate(this.p, 0.0F);
         this.b(var1, 978.0F, 275.0F, 1129.0F, 345.0F, 8.0F, -729673);
         this.r(var1, -5610144, 965.0F, 279.0F, 992.0F, 245.0F, 1116.0F, 245.0F, 1142.0F, 279.0F);
         this.b(var1, 1027.0F, 297.0F, 1069.0F, 344.0F, 6.0F, -10252931);
         z(this, var1, "✂", 1048.0F, 322.0F, 24.0F, this.P, null, null, 448);
         this.q(var1, 1048.0F, 360.0F, 158.0F, "Салон ухода", this.P, 15.0F);
         var1.translate(0.0F, -this.r);
         this.b(var1, 1170.0F, 350.0F, 1230.0F, 380.0F, 8.0F, this.M);
         int var10 = this.a.h;
         int var11 = Math.min(var10, 6);

         for (int var8 = 0; var8 < var11; var8++) {
            var4 = var8 * 8 + 1176.0F;
            var6 = 8;
            var5 = var8 % 2 * 6;
            float var7 = 18;
            this.r(var1, this.Q, var4, 359.0F, var6 + var4, 341.0F - var5, var7 + var4, 360.0F);
         }

         StringBuilder var12 = new StringBuilder("Собрать · ");
         var12.append(var10);
         this.q(var1, 1200.0F, 386.0F, 104.0F, var12.toString(), this.Q, 13.0F);
         var1.restore();
      }

      var5 = this.o();
      var4 = this.h0;
      TypeUpperC var20 = this.u;
      if (var4 * var3 + 960.0F + var5 > var20.a.left - var2 && this.o() < var20.a.right + var2) {
         var1.save();
         var1.translate(this.q, 0.0F);
         this.b(var1, 1568.0F, 274.0F, 1718.0F, 343.0F, 7.0F, -2119574);
         this.b(var1, 1559.0F, 255.0F, 1727.0F, 285.0F, 6.0F, -11960976);

         for (int var19 = var9; var19 < 4; var19++) {
            var2 = var19 * 40;
            this.b(var1, var2 + 1570.0F, 255.0F, var2 + 1587.0F, 285.0F, 3.0F, this.P);
         }

         this.p(var1, 1640.0F, 309.0F, 13.0F, 13.0F, this.Q);
         this.q(var1, 1640.0F, 356.0F, 167.0F, "Лавка · покупки и продажа", this.P, 12.0F);
         var1.restore();
      }
   }

   public final void j(Canvas var1, long var2) {
      float var4 = this.o();
      if (!(this.h0 * 2 + 960.0F + var4 < 2820.0F)) {
         this.b(var1, 2840.0F, 115.0F, 3520.0F, 359.0F, 70.0F, -5520258);
         z(this, var1, "СОЛНЕЧНАЯ ПОЛЯНА", 3220.0F, 139.0F, 17.0F, this.O, null, null, 448);
         byte var8 = 0;

         for (int var6 = 0; var6 < 39; var6++) {
            float var5 = var6 * 83 % 605 + 2880.0F;
            var4 = var6 * 41 % 157 + 181.0F;
            int var7;
            if (var6 % 3 == 0) {
               var7 = -1334120;
            } else {
               var7 = this.P;
            }

            this.p(var1, var5, var4, 4.0F, 4.0F, var7);
            this.p(var1, var5, var4, 1.6F, 1.6F, this.Q);
         }

         this.r(var1, this.M, 3335.0F, 318.0F, 3357.0F, 221.0F, 3393.0F, 221.0F, 3415.0F, 318.0F);
         this.b(var1, 3367.0F, 285.0F, 3383.0F, 318.0F, 3.0F, this.N);
         var1.save();
         var1.rotate((float)(var2 % 8000) * 0.045F, 3375.0F, 227.0F);

         for (int var10 = var8; var10 < 4; var10++) {
            this.b(var1, 3370.0F, 178.0F, 3380.0F, 223.0F, 3.0F, this.P);
            var1.rotate(90.0F, 3375.0F, 227.0F);
         }

         var1.restore();
         this.p(var1, 3375.0F, 227.0F, 7.0F, 7.0F, this.N);
      }
   }

   public final void k(Canvas var1, long var2, long var4) {
      float var7 = this.o();
      RectF var19 = this.k;
      float var8 = var19.right;
      float var6 = 40;
      if (!(var7 > var8 + var6)) {
         float var9 = this.o();
         var7 = this.h0;
         var8 = 2;
         if (!(var7 * var8 + 960.0F + var9 < var19.left - var6)) {
            for (RectF var21 : this.n) {
               this.b(var1, var21.left, var21.top, var21.right, var21.bottom, 3.0F, -5408429);
            }

            int var14 = 0;

            while (true) {
               var6 = this.m;
               var7 = this.l;
               if (var14 >= 17) {
                  var9 = Math.abs(this.T - var7);
                  FarmState var60 = this.a;
                  boolean var52;
                  if ((!(var9 < 46.0F) || !(Math.abs(this.U - var19.bottom) < 38.0F))
                     && (var60.j < 0 || !(Math.abs(this.q0 - var7) < 46.0F) || !(Math.abs(this.r0 - var19.bottom) < 38.0F))) {
                     var52 = false;
                  } else {
                     var52 = true;
                  }

                  var9 = var7 - var6;
                  if (var52) {
                     var6 = 3;
                     var7 = var19.bottom;
                     this.b(var1, var9 - var6, var7 - 34, var9 + var6, var7, 2.0F, this.Q);
                  } else {
                     float var46 = var19.bottom;
                     float var49 = 4;
                     this.b(var1, var9, var46 - var49, var7 + var6, var46 + var49, 3.0F, this.Q);
                  }

                  var6 = var19.bottom;
                  this.q(var1, this.l, var6 + 19.0F, 76.0F, "Калитка", this.P, 12.0F);
                  var7 = var19.centerX();
                  var9 = var19.top;
                  var6 = 14;
                  StringBuilder var55 = new StringBuilder("Общий загон · ");
                  var55.append(CatCatalog.TOTAL_CATS);
                  this.q(var1, var7, var9 - var6, 177.0F, var55.toString(), this.P, 14.0F);

                  for (TypeUpperC var56 : this.o) {
                     int var16 = var56.e;
                     var19 = var56.a;
                     var9 = var19.centerX();
                     if (var16 != var60.j && var60.o[var16] <= 0L) {
                        float var47 = this.o();
                        var6 = 60;
                        var7 = this.o();
                        if (var9 <= this.h0 * var8 + 960.0F + var7 + var6 && var47 - var6 <= var9) {
                           var47 = var19.bottom - 3;
                           float var50 = (float)Math.sin(var4 * 0.004 + var16);
                           List var58 = CatCatalog.NAMES;
                           if (var16 < var58.size()) {
                              var52 = true;
                           } else {
                              var52 = false;
                           }

                           int var17 = CatCatalog.catalogIndex(var16);
                           boolean var15;
                           if (var17 % 3 == 0) {
                              var15 = true;
                           } else {
                              var15 = false;
                           }

                           boolean var18;
                           if (var15 == var52) {
                              var18 = true;
                           } else {
                              var18 = false;
                           }

                           if (var17 % 2 == 0) {
                              var15 = true;
                           } else {
                              var15 = false;
                           }

                           var7 = 1.0F;
                           if (var15 == var52) {
                              var6 = -1.0F;
                           } else {
                              var6 = 1.0F;
                           }

                           this.g(var1, var16, var9, var47 + var50, 34.0F, var18, var6);
                           String var59;
                           if (var60.g[var16] > var2) {
                              var59 = "Отдыхает";
                           } else {
                              var59 = (String)var58.get(CatCatalog.catalogIndex(var16));
                           }

                           Paint var22 = this.J;
                           var22.setTypeface(this.S);
                           var22.setTextSize(8.0F);
                           var6 = var22.measureText(var59);
                           if (var6 < 1.0F) {
                              var6 = var7;
                           }

                           var6 = Math.min(8.0F, 336.0F / var6);
                           this.q(var1, var9, var47 + 7, 45.0F, var59, this.P, var6);
                        }
                     }
                  }
                  break;
               }

               var9 = var19.left;
               float var10 = var14;
               float var13 = var19.width() / 16 * var10 + var9;
               float var12 = 3;
               var9 = var13 - var12;
               float var11 = var19.top;
               var10 = 9;
               var12 = var13 + var12;
               this.b(var1, var9, var11 - var10, var12, var11 + var10, 2.0F, -1326201);
               if (Math.abs(var13 - var7) > var6) {
                  var6 = var19.bottom;
                  this.b(var1, var9, var6 - var10, var12, var6 + var10, 2.0F, -1326201);
               }

               var14++;
            }
         }
      }
   }

   public final void l(Canvas var1, long var2) {
      boolean var10 = this.c0;
      float var5 = 0.0F;
      float var4;
      if (var10) {
         var4 = (float)Math.sin(var2 * 0.022) * 4.0F;
      } else {
         var4 = 0.0F;
      }

      if (this.c0) {
         var5 = 0.55F * Math.abs(var4);
      }

      this.p(var1, this.T, this.U + 1, 18.0F, 6.0F, -8550822);
      float var6 = this.T;
      float var7 = 7;
      float var8 = this.U;
      float var9 = 3;
      this.p(var1, var6 - var7, var8 - var9 + var4, 4.5F, 6.0F, this.N);
      this.p(var1, this.T + var7, this.U - var9 - var4, 4.5F, 6.0F, this.N);
      var1.save();
      var1.translate(this.T, this.U - var5);
      var1.scale(this.d0, 1.0F);
      this.b(var1, -13.0F, -28.0F, 13.0F, -7.0F, 7.0F, -13471896);
      this.b(var1, -5.0F, -24.0F, 7.0F, -8.0F, 3.0F, -10773877);
      this.p(var1, 1.0F, -34.0F, 11.0F, 10.0F, -803439);
      this.p(var1, 7.0F, -35.0F, 1.5F, 1.6F, this.N);
      this.p(var1, 0.0F, -46.0F, 11.0F, 8.0F, this.Q);
      this.p(var1, 0.0F, -41.0F, 17.0F, 4.0F, -1726645);
      var1.restore();
   }

   public final void m(Canvas var1) {
      float var2 = this.v.a.centerX();
      this.b(var1, 1678.0F, 121.0F, 1821.0F, 165.0F, 8.0F, -1908281);
      this.r(var1, -10917477, 1669.0F, 128.0F, 1691.0F, 106.0F, 1807.0F, 106.0F, 1830.0F, 128.0F);
      this.b(var1, 1733.0F, 133.0F, 1765.0F, 165.0F, 5.0F, -12167303);
      this.p(var1, 1704.0F, 144.0F, 10.0F, 8.0F, this.Q);
      this.p(var1, 1793.0F, 144.0F, 10.0F, 8.0F, this.Q);
      long[] var7 = this.a.o;
      int var6 = var7.length;
      int var3 = 0;
      int var4 = 0;

      while (var3 < var6) {
         int var5 = var4;
         if (var7[var3] > 0L) {
            var5 = var4 + 1;
         }

         var3++;
         var4 = var5;
      }

      String var8;
      if (var4 == 0) {
         var8 = "Сон-Центр";
      } else {
         StringBuilder var9 = new StringBuilder("Сон-Центр · спят: ");
         var9.append(var4);
         var8 = var9.toString();
      }

      this.q(var1, var2, 176.0F, 153.0F, var8, this.P, 14.0F);
   }

   public final void n(Canvas var1, long var2, boolean var4) {
      RectF var15 = this.C;
      this.b(var1, var15.left, var15.top, var15.right, var15.bottom, 18.0F, this.O);
      String var24 = this.getContext().getString(dev.wintr.suite.R.string.app_name);
      com.nachofarm.runtime.k.TypeC.b(var24, "getString(...)");
      Typeface var16 = this.R;
      com.nachofarm.runtime.k.TypeC.b(var16, "titleFont");
      z(this, var1, var24, 47.0F, 51.0F, 30.0F, this.P, var16, null, 256);
      var15 = this.D;
      this.b(var1, var15.left, var15.top, var15.right, var15.bottom, 12.0F, this.Q);
      z(this, var1, "♪  Музыка", var15.centerX(), 50.0F, 16.0F, this.O, null, null, 448);
      var15 = this.E;
      this.b(var1, var15.left, var15.top, var15.right, var15.bottom, 12.0F, this.P);
      z(this, var1, "Куда идти?", var15.centerX(), 50.0F, 16.0F, this.O, null, null, 448);
      StringBuilder var27 = new StringBuilder("Котики ");
      var27.append(CatCatalog.TOTAL_CATS);
      var27.append("   ·   Начос ");
      FarmState var18 = this.a;
      var27.append(var18.i);
      var27.append("   ·   Монеты ");
      var27.append(var18.d);
      String var28 = var27.toString();
      Align var35 = Align.RIGHT;
      z(this, var1, var28, 912.0F, 50.0F, 19.0F, this.P, null, var35, 128);
      boolean[] var29 = var18.u;
      int var10 = var29.length;
      byte var9 = 0;
      int var6 = 0;
      int var8 = 0;

      while (var6 < var10) {
         int var7 = var8;
         if (var29[var6]) {
            var7 = var8 + 1;
         }

         var6++;
         var8 = var7;
      }

      float var5 = this.A.centerX();
      StringBuilder var30 = new StringBuilder("Альбом · ");
      var30.append(var8);
      var30.append('/');
      var30.append(CatCatalog.TOTAL_CATS);
      this.q(var1, var5, 89.0F, 148.0F, var30.toString(), this.Q, 14.0F);
      String var31;
      if (var4) {
         var31 = "Ночь";
      } else {
         var31 = "День";
      }

      long var13 = var2 - var18.p;
      long var11 = var13;
      if (var13 < 0L) {
         var11 = 0L;
      }

      var11 = t(60000L - var11 % 60000L);
      StringBuilder var36 = new StringBuilder();
      var36.append(var31);
      var36.append(" · ");
      var36.append(var11);
      var36.append(" с");
      this.q(var1, 854.0F, 87.0F, 138.0F, var36.toString(), this.P, 14.0F);
      var11 = var18.k;
      String var17 = null;
      String var33;
      if (var11 > var2) {
         StringBuilder var32 = new StringBuilder("Сапоги ");
         var32.append(t(var18.k - var2));
         var32.append(" с");
         var33 = var32.toString();
      } else {
         var33 = null;
      }

      String var38;
      if (var18.f > var2) {
         StringBuilder var37 = new StringBuilder("Удобрение ");
         var37.append(t(var18.f - var2));
         var37.append(" с");
         var38 = var37.toString();
      } else {
         var38 = null;
      }

      if (var18.l) {
         var17 = "Начос ×2";
      }

      ArrayList var19 = new ArrayList();

      for (int var20 = var9; var20 < 3; var20++) {
         String var39 = new String[]{var33, var38, var17}[var20];
         if (var39 != null) {
            var19.add(var39);
         }
      }

      if (!var19.isEmpty()) {
         String var34 = com.nachofarm.runtime.c.TypeJ.l(var19, "   ·   ", null, null, null, 62);
         if (var4) {
            var6 = this.P;
         } else {
            var6 = this.O;
         }

         z(this, var1, var34, 48.0F, 92.0F, 14.0F, var6, null, null, 384);
      }
   }

   public final float o() {
      float var3 = this.T;
      float var1 = this.h0;
      float var2 = 2;
      var3 -= (var1 * var2 + 960.0F) / var2;
      var2 = this.g - (var1 * var2 + 960.0F);
      var1 = var2;
      if (var2 < 0.0F) {
         var1 = 0.0F;
      }

      if (!(0.0F > var1)) {
         if (var3 < 0.0F) {
            var2 = 0.0F;
         } else {
            var2 = var3;
            if (var3 > var1) {
               var2 = var1;
            }
         }

         return var2;
      } else {
         StringBuilder var4 = new StringBuilder("Cannot coerce value to an empty range: maximum ");
         var4.append(var1);
         var4.append(" is less than minimum 0.0.");
         throw new IllegalArgumentException(var4.toString());
      }
   }

   @Override
   public final void onDetachedFromWindow() {
      Dialog var1 = this.u0;
      if (var1 != null) {
         var1.dismiss();
      }

      this.u0 = null;
      super.onDetachedFromWindow();
   }

   @Override
   public final void onDraw(Canvas var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "canvas");
      long var19 = SystemClock.uptimeMillis();
      long var23 = System.currentTimeMillis();
      long var21 = var19 - this.b0;
      long var17;
      if (var21 < 0L) {
         var17 = 0L;
      } else {
         var17 = var21;
         if (var21 > 50L) {
            var17 = 50L;
         }
      }

      this.b0 = var19;
      Dialog var26 = this.u0;
      com.nachofarm.runtime.c.TypeH var28 = this.I;
      FarmState var27 = this.a;
      if (var26 == null || !var26.isShowing()) {
         if (var27.j >= 0) {
            com.nachofarm.runtime.c.TypeH var29 = this.t0;
            PointF var153;
            if (var29.isEmpty()) {
               var153 = null;
            } else {
               Object[] var154 = var29.b;
               int var9 = var29.a;
               var153 = (PointF)var154[var29.i(com.nachofarm.runtime.c.TypeK.f(var29) + var9)];
            }

            if (var153 == null || (float)Math.hypot(this.T - var153.x, this.U - var153.y) >= 9.0F) {
               var29.c(new PointF(this.T, this.U));
            }

            if (var29.isEmpty()) {
               throw new NoSuchElementException("ArrayDeque is empty.");
            }

            PointF var30 = (PointF)var29.b[var29.a];
            float var3 = (float)Math.hypot(var30.x - this.q0, var30.y - this.r0);
            boolean var102;
            if (var29.c > 3) {
               var102 = true;
            } else {
               var102 = false;
            }

            if (var102 && var3 < 2.0F) {
               var29.k();
            } else if (var102 && var3 != 0.0F) {
               float var4 = (float)var17;
               FarmState var156 = var27;
               float var2;
               if (var23 < var156.k) {
                  var2 = 0.82F;
               } else {
                  var2 = 0.66F;
               }

               var4 = Math.min(var4 * var2, var3);
               var2 = var30.x;
               if (Math.abs(var2 - this.q0) > 2.0F) {
                  if (var30.x > this.q0) {
                     var2 = 1.0F;
                  } else {
                     var2 = -1.0F;
                  }

                  this.s0 = var2;
               }

               var2 = this.q0;
               this.q0 = (var30.x - var2) * var4 / var3 + var2;
               var2 = this.r0;
               this.r0 = (var30.y - var2) * var4 / var3 + var2;
               if (var4 >= var3) {
                  var29.k();
               }
            }
         }

         FarmState var157 = var27;
         float var64 = this.V - this.T;
         float var51 = this.W - this.U;
         float var5 = (float)Math.hypot(var64, var51);
         float var6 = (float)var17;
         float var35;
         if (var23 < var157.k) {
            var35 = 0.5735F;
         } else {
            var35 = 0.37F;
         }

         var35 = var6 * var35;
         boolean var25;
         if (var5 > var35) {
            var25 = true;
         } else {
            var25 = false;
         }

         this.c0 = var25;
         if (var25) {
            var6 = this.T;
            this.T = var64 / var5 * var35 + var6;
            var6 = this.U;
            this.U = var51 / var5 * var35 + var6;
            if (var64 > 1.0F) {
               this.d0 = 1.0F;
            }

            if (var64 < -1.0F) {
               this.d0 = -1.0F;
            }
         } else {
            this.T = this.V;
            this.U = this.W;
            if (!var28.isEmpty()) {
               PointF var165 = (PointF)var28.k();
               this.V = var165.x;
               this.W = var165.y;
               this.c0 = true;
            } else {
               TypeUpperC var180 = this.a0;
               label461:
               if (var180 != null) {
                  this.a0 = null;
                  int var103 = var180.d.ordinal();
                  int var10 = var180.e;
                  String var158;
                  switch (var103) {
                     case 0:
                        var103 = var157.e;
                        int var113;
                        if (var103 >= 3) {
                           var113 = 6;
                        } else if (var103 >= 1) {
                           var113 = 5;
                        } else {
                           var113 = 4;
                        }

                        if (var10 >= var113) {
                           StringBuilder var184 = new StringBuilder("Грядка откроется после ");
                           String var164;
                           if (var10 == 4) {
                              var164 = "1 заказа";
                           } else {
                              var164 = "3 заказов";
                           }

                           var184.append(var164);
                           var184.append('.');
                           var158 = var184.toString();
                        } else {
                           long[] var185 = var157.a;
                           var17 = var185[var10];
                           if (var17 == 0L) {
                              if (var23 < var157.f) {
                                 var113 = 5000;
                              } else {
                                 var113 = 10000;
                              }

                              var185[var10] = var113 + var23;
                              var158 = "Кукуруза посажена.";
                           } else if (var17 > var23) {
                              var158 = "Кукуруза ещё растёт.";
                           } else {
                              var185[var10] = 0L;
                              var157.b += 2;
                              var158 = "Собрано 2 початка!";
                           }
                        }
                        break;
                     case 1:
                        var103 = var157.b;
                        if (var103 < 3) {
                           var158 = "Для начос нужны 3 початка.";
                        } else {
                           var157.b = var103 - 3;
                           var157.c++;
                           var158 = "Приготовлена порция начос!";
                        }
                        break;
                     case 2:
                        var103 = var157.e;
                        List var182 = var157.w;
                        TypeUpperF var183 = (TypeUpperF)var182.get(var103 % var182.size());
                        var103 = var183.b;
                        var10 = var157.c;
                        int var132 = var103 - (var157.i + var10);
                        if (var132 > 0) {
                           StringBuilder var161 = new StringBuilder("Нужно ещё ");
                           var161.append(var132);
                           var161.append(" начос. Собери их у салона или приготовь на кухне.");
                           var158 = var161.toString();
                        } else {
                           var10 = Math.min(var10, var103);
                           var157.c -= var10;
                           var157.i -= var103 - var10;
                           var10 = var157.d;
                           var103 = var183.c;
                           var157.d = var10 + var103;
                           var10 = var157.e + 1;
                           var157.e = var10;
                           if (var10 != 1 && var10 != 3) {
                              StringBuilder var163 = new StringBuilder("Заказ готов! +");
                              var163.append(var103);
                              var163.append(" монет.");
                              var158 = var163.toString();
                           } else {
                              StringBuilder var162 = new StringBuilder("Заказ принят! +");
                              var162.append(var103);
                              var162.append(" монет. Открылась новая грядка.");
                              var158 = var162.toString();
                           }
                        }
                        break;
                     case 3:
                        this.post(new TypeG(this, var180, 1));
                        break label461;
                     case 4:
                        var103 = var157.j;
                        if (var103 >= 0) {
                           this.post(new TypeUpperB(this, var103, 0));
                           break label461;
                        }

                        var158 = var157.c(var23);
                        break;
                     case 5:
                        var103 = var157.h;
                        if (var103 == 0) {
                           var158 = "Корзина пуста. Начос выпадают после стрижки.";
                        } else {
                           var157.h = 0;
                           var157.i += var103;
                           StringBuilder var160 = new StringBuilder("Собрано ");
                           var160.append(var103);
                           var160.append(" начос. Лавка находится дальше справа →");
                           var158 = var160.toString();
                        }
                        break;
                     case 6:
                        this.post(new TypeW(this, 0));
                        break label461;
                     case 7:
                        this.post(new TypeW(this, 1));
                        break label461;
                     case 8:
                        if (var157.j != var10) {
                           break label461;
                        }

                        var158 = var157.a(var10, var23);
                        break;
                     case 9:
                        this.post(new TypeW(this, 2));
                        break label461;
                     case 10:
                        var17 = var157.s;
                        if (var17 == 0L) {
                           var157.s = 8000 + var23;
                           var158 = "Удочка заброшена. Подожди 8 секунд и проверь поплавок.";
                        } else if (var17 > var23) {
                           var158 = "Поплавок ещё не клюнул.";
                        } else {
                           var157.s = 0L;
                           var157.q++;
                           var158 = "Поймана рыбка! Угости котика через его меню.";
                        }
                        break;
                     case 11:
                        if (var157.t > var23) {
                           var158 = "Яблоки ещё созревают.";
                        } else {
                           var157.r += 2;
                           var157.t = 45000 + var23;
                           var158 = "Собрано два яблока. Возьми их на пикник на дальнем лугу.";
                        }
                        break;
                     case 12:
                        int var11 = var157.j;
                        if (var11 < 0) {
                           var158 = "Возьми котика на прогулку и приходите на пикник.";
                        } else {
                           int[] var181 = var157.m;
                           var103 = Math.min(3, 20 - var181[var11]);
                           if (var103 == 0) {
                              var158 = "Вы уже лучшие друзья. Можно просто посидеть вместе.";
                           } else {
                              var10 = var157.r;
                              if (var10 <= 0) {
                                 var158 = "Захвати яблоко для себя в саду. Для котика здесь есть игрушки.";
                              } else {
                                 var157.r = var10 - 1;
                                 var181[var11] += var103;
                                 StringBuilder var159 = new StringBuilder("Пикник удался! +");
                                 var159.append(var103);
                                 var159.append(" к дружбе.");
                                 var158 = var159.toString();
                              }
                           }
                        }
                        break;
                     case 13:
                        var103 = var157.j;
                        if (var103 >= 0) {
                           this.post(new TypeUpperB(this, var103, 1));
                           break label461;
                        }

                        var158 = "Приходи с котиком, чтобы сделать портрет.";
                        break;
                     default:
                        throw new com.nachofarm.runtime.b.TypeA();
                  }

                  this.u(var158, var19);
               }
            }
         }
      }

      var21 = var23 - var27.p;
      var17 = var21;
      if (var21 < 0L) {
         var17 = 0L;
      }

      boolean var152;
      if (var17 / 60000L % 2 == 1L) {
         var152 = true;
      } else {
         var152 = false;
      }

      var1.drawColor(-9462947);
      float var37 = this.getWidth();
      float var52 = this.g0;
      var52 = 65 * this.e0 + var52;
      Paint var186 = this.J;
      LinearGradient var166;
      if (var152) {
         var166 = this.j0;
      } else {
         var166 = this.i0;
      }

      var186.setShader(var166);
      float var65 = 15;
      float var68 = this.e0;
      var17 = var19;
      var1.drawRect(0.0F, 0.0F, var37, var68 * var65 + var52, var186);
      var186.setShader(null);
      float var7 = var37 * 0.81F;
      float var81 = var52 * 0.29F;
      var68 = Math.min(0.04F * var37, 0.15F * var52);
      if (var152) {
         this.p(var1, var7, var81, var68, var68, -3384);
         int var115 = 0;

         while (true) {
            var19 = var17;
            if (var115 >= 20) {
               break;
            }

            var81 = var115 * 37 % 93 / 100.0F;
            var68 = var115 * 23 % 67 / 100.0F;
            var7 = this.e0 * 2;
            this.p(var1, (var81 + 0.03F) * var37, (var68 + 0.06F) * var52, var7, var7, -1972745);
            var115++;
         }
      } else {
         this.p(var1, var7, var81, var68, var68, -8544);
         int var116 = 0;

         while (true) {
            var19 = var17;
            if (var116 >= 4) {
               break;
            }

            float var8 = var116;
            var7 = (float)(var17 % 120000);
            var81 = 120;
            var68 = this.e0;
            var7 = (var7 * 0.003F + (var8 * 0.27F + 0.05F) * var37) % (var81 * var68 + var37) - 40 * var68;
            var81 = (var116 % 2 * 0.17F + 0.22F) * var52;
            this.p(var1, var7, 7 * var68 + var81, 53 * var68, 10 * var68, -905971480);
            var68 = 12;
            var8 = this.e0;
            this.p(var1, var7 - var68 * var8, var81, 23 * var8, 13 * var8, -570427160);
            var116++;
         }
      }

      Path var167 = new Path();
      var167.moveTo(0.0F, var52);

      for (int var117 = 1; var117 < 8; var117++) {
         var68 = var117 * var37 / 7;
         var167.quadTo(var68 - var37 / 14, var52 - (var117 % 3 * 12 + 15) * this.e0, var68, var52);
      }

      var68 = 16;
      var167.lineTo(var37, this.e0 * var68 + var52);
      var167.lineTo(0.0F, this.e0 * var68 + var52);
      var167.close();
      int var118;
      if (var152) {
         var118 = -10916488;
      } else {
         var118 = -7491967;
      }

      var186.setColor(var118);
      var1.drawPath(var167, var186);
      var1.save();
      var1.translate(this.f0, this.g0);
      var37 = this.e0;
      var1.scale(var37, var37);
      var37 = this.h0;
      var1.clipRect(-var37, 0.0F, var37 + 960.0F, 540.0F);
      var1.save();
      var1.translate(-(this.o() + this.h0), 0.0F);
      var37 = 28;
      var52 = this.g;
      var37 = var52 - var37;
      this.b(var1, 28.0F, 57.0F, var37, 488.0F, 32.0F, -6768777);

      for (Object point : this.L) {
         com.nachofarm.runtime.b.TypeB var187 = (com.nachofarm.runtime.b.TypeB) point;
         this.p(var1, ((Number)var187.a).floatValue(), ((Number)var187.b).floatValue(), 2.6F, 1.2F, -5061502);
      }

      this.b(var1, 62.0F, 131.0F, 491.0F, 379.0F, 25.0F, -4603260);
      this.b(var1, 44.0F, 385.0F, var52 - 35, 449.0F, 31.0F, -2573180);
      var81 = this.l;
      this.b(var1, var81 - var68, this.k.bottom, var81 + var68, 406.0F, 9.0F, -2573180);
      this.b(var1, 521.0F, 246.0F, 913.0F, 305.0F, 28.0F, -2573180);
      this.b(var1, 496.0F, 242.0F, 565.0F, 438.0F, 31.0F, -2573180);
      int var130 = (int)((var52 - 90.0F) / 43.0F);
      if (var130 >= 0) {
         var118 = 0;

         while (true) {
            var52 = var118 * 43 + 50.0F;
            var68 = var52 + 46;
            if (var68 < var37) {
               this.b(var1, var52, 468.0F, var68, 474.0F, 2.0F, -5207457);
            }

            this.b(var1, var52, 460.0F, var52 + 8, 483.0F, 3.0F, -1982847);
            if (var118 == var130) {
               break;
            }

            var118++;
         }
      }

      for (Object point : com.nachofarm.runtime.c.TypeK.g(
         new com.nachofarm.runtime.b.TypeB(31.0F, 125.0F),
         new com.nachofarm.runtime.b.TypeB(929.0F, 138.0F),
         new com.nachofarm.runtime.b.TypeB(30.0F, 344.0F),
         new com.nachofarm.runtime.b.TypeB(47.0F, 488.0F),
         new com.nachofarm.runtime.b.TypeB(919.0F, 492.0F)
      )) {
         com.nachofarm.runtime.b.TypeB var188 = (com.nachofarm.runtime.b.TypeB) point;
         var81 = ((Number)var188.a).floatValue();
         var7 = ((Number)var188.b).floatValue();
         var68 = var7 + var65;
         this.p(var1, var81, var68, 29.0F, 10.0F, -10714548);
         var37 = 4;
         var52 = var7 - 17;
         this.b(var1, var81 - var37, var52, var81 + var37, var68, 2.0F, this.N);
         this.p(var1, var81, var52, 24.0F, 25.0F, -13343924);
         this.p(var1, var81 - 7, var7 - 24, 15.0F, 15.0F, -11106981);
      }

      z(this, var1, "КУКУРУЗНОЕ ПОЛЕ", 80.0F, 121.0F, 16.0F, this.O, null, null, 384);
      this.b(var1, 1390.0F, 109.0F, 1650.0F, 219.0F, 32.0F, -7820955);
      this.b(var1, 1830.0F, 118.0F, 2180.0F, 307.0F, 90.0F, -9659261);
      this.b(var1, 1849.0F, 132.0F, 2161.0F, 287.0F, 76.0F, -8801113);
      this.b(var1, 2310.0F, 124.0F, 2790.0F, 266.0F, 42.0F, -5585288);

      for (int var120 = 0; var120 < 15; var120++) {
         label401: {
            var68 = var120 * 99 + 1394.0F;
            if (var68 < 1650.0F) {
               var37 = var120 % 3 * 8;
               var52 = 152.0F;
            } else {
               if (var68 < 1830.0F) {
                  continue;
               }

               if (var68 > 2820.0F) {
                  break;
               }

               if (var68 <= 2180.0F) {
                  var37 = 339.0F;
                  break label401;
               }

               var37 = var120 % 3 * 30;
               var52 = 176.0F;
            }

            var37 += var52;
         }

         var52 = var37 + var65;
         this.p(var1, var68, var52, 26.0F, 10.0F, -9268393);
         var81 = 5;
         this.b(var1, var68 - var81, var37 - 13, var68 + var81, var52, 3.0F, this.N);
         this.p(var1, var68, var37 - 12, 22.0F, 24.0F, -12093612);
         this.p(var1, var68 - 7, var37 - 19, 14.0F, 15.0F, -9660324);
      }

      z(this, var1, "ЯБЛОНЕВЫЙ САД", 1520.0F, 122.0F, 17.0F, this.O, null, null, 448);
      z(this, var1, "ПРУД", 2005.0F, 109.0F, 17.0F, this.O, null, null, 448);
      z(this, var1, "ДАЛЬНИЙ ЛУГ", 2530.0F, 121.0F, 17.0F, this.O, null, null, 448);
      var17 = t(var27.t - var23);
      this.p(var1, 1520.0F, 182.0F, 14.0F, 12.0F, -3713974);
      String var170;
      if (var17 == 0L) {
         var170 = "Собрать яблоки";
      } else {
         StringBuilder var171 = new StringBuilder("Яблоки · ");
         var171.append(var17);
         var171.append(" с");
         var170 = var171.toString();
      }

      this.q(var1, 1520.0F, 210.0F, 155.0F, var170, this.P, 14.0F);
      this.b(var1, 1959.0F, 274.0F, 2041.0F, 323.0F, 5.0F, this.M);

      for (int var121 = 0; var121 < 4; var121++) {
         var37 = var121 * 11.0F;
         this.b(var1, 1959.0F, var37 + 278.0F, 2041.0F, var37 + 284.0F, 2.0F, -2973069);
      }

      var17 = t(var27.s - var23);
      String var172;
      if (var27.s == 0L) {
         var172 = "Рыбалка";
      } else if (var17 > 0L) {
         StringBuilder var173 = new StringBuilder("Поплавок · ");
         var173.append(var17);
         var173.append(" с");
         var172 = var173.toString();
      } else {
         var172 = "Забрать рыбку";
      }

      var21 = var27.s;
      var130 = this.Q;
      var118 = this.P;
      if (var21 > 0L) {
         var37 = (float)Math.sin(var19 * 0.006);
         var52 = 14;
         this.p(var1, 2000.0F, 258.0F, 4 * var37 + var52, 3.0F, -4924976);
         var52 = 2;
         int var133;
         if (var17 == 0L) {
            var133 = var130;
         } else {
            var133 = var118;
         }

         this.p(var1, 2000.0F, var52 * var37 + 255.0F, 4.0F, 6.0F, var133);
      }

      int var134;
      if (var27.s > 0L && var17 == 0L) {
         var134 = var130;
      } else {
         var134 = var118;
      }

      this.q(var1, 2000.0F, 337.0F, 145.0F, var172, var134, 14.0F);
      this.b(var1, 2397.0F, 157.0F, 2473.0F, 199.0F, 7.0F, -2584969);
      var134 = 0;

      byte var12;
      for (var12 = 3; var134 < var12; var134++) {
         var37 = var134 * 24;
         this.b(var1, var37 + 2405.0F, 157.0F, var37 + 2416.0F, 199.0F, 3.0F, -15452);
      }

      this.q(var1, 2435.0F, 217.0F, 121.0F, "Пикник · 1 яблоко", this.P, 12.0F);
      this.b(var1, 2575.0F, 151.0F, 2675.0F, 206.0F, 7.0F, -11306641);
      this.b(var1, 2583.0F, 157.0F, 2667.0F, 201.0F, 5.0F, -467803);
      this.b(var1, 2600.0F, 165.0F, 2650.0F, 193.0F, 6.0F, this.O);
      this.p(var1, 2625.0F, 179.0F, 9.0F, 9.0F, this.P);
      this.p(var1, 2625.0F, 179.0F, 6.0F, 6.0F, -9925202);
      this.q(var1, 2625.0F, 216.0F, 137.0F, "Фотоуголок", this.P, 14.0F);
      this.b(var1, 2754.0F, 324.0F, 2794.0F, 351.0F, 6.0F, this.N);
      this.b(var1, 2761.0F, 330.0F, 2787.0F, 345.0F, 5.0F, this.Q);
      this.p(var1, 2774.0F, 337.0F, 6.0F, 7.0F, this.P);
      this.q(var1, 2774.0F, 364.0F, 75.0F, "Фонарик", this.P, 11.0F);

      for (Object plot : this.d) {
         TypeUpperC var174 = (TypeUpperC) plot;
         RectF var190 = var174.a;
         var68 = var190.left;
         var52 = var190.top;
         var37 = var190.centerX();
         var134 = var27.e;
         byte var137;
         if (var134 >= var12) {
            var137 = 6;
         } else if (var134 >= 1) {
            var137 = 5;
         } else {
            var137 = 4;
         }

         int var15 = var174.e;
         boolean locked = var15 >= var137;
         var17 = var27.a[var15];
         boolean planted = var17 != 0L;
         boolean ready = planted && var17 <= var23;

         var65 = 4;
         var7 = var68 + 116;
         this.b(var1, var68, var52 + var65, var7, var52 + 94, 12.0F, -9142450);
         var81 = 90;
         int var14;
         if (locked) {
            var14 = -7898788;
         } else {
            var14 = this.M;
         }

         this.b(var1, var68, var52, var7, var52 + var81, 12.0F, var14);

         for (int var140 = 0; var140 < var12; var140++) {
            var7 = 10;
            var81 = 17;
            float var99 = var140 * 18;
            this.b(var1, var68 + var7, var52 + var81 + var99, var68 + 106, var52 + 23 + var99, 3.0F, -9419216);
         }

         if (!locked && planted) {
            for (int var141 = 0; var141 < var12; var141++) {
               var7 = var68 + 25 + var141 * 32;
               var81 = var52 + 46;
               float var100 = 2;
               this.b(var1, var7 - var100, var81 - 26, var7 + var100, var81 + 8, 2.0F, -10253496);
               var100 = 6;
               this.p(var1, var7 - var100, var81 - var65, 8.0F, 4.0F, -6112675);
               this.p(var1, var7 + var100, var81 + var12, 8.0F, 4.0F, -9332665);
               if (ready) {
                  this.p(var1, var7, var81 - 20, 7.0F, 12.0F, this.Q);
               }
            }
         }

         String var175;
         if (locked) {
            if (var15 == 4) {
               var175 = "После 1 заказа";
            } else {
               var175 = "После 3 заказов";
            }
         } else if (ready) {
            var175 = "Собрать";
         } else if (var17 > var23) {
            StringBuilder var176 = new StringBuilder();
            var176.append(t(var17 - var23));
            var176.append(" с");
            var175 = var176.toString();
         } else {
            var175 = "Посадить";
         }

         var65 = 73;
         int labelColor = ready ? var130 : var118;
         this.q(var1, var37, var52 + var65, 102.0F, var175, labelColor, 14.0F);
      }

      this.e(var1);
      this.k(var1, var23, var19);
      this.i(var1);
      this.m(var1);
      this.j(var1, var19);
      var118 = var27.j;
      if (var118 >= 0) {
         this.g(var1, var118, this.q0, this.r0, 48.0F, true, this.s0);
      }

      if (this.c0) {
         PointF var177;
         if (var28.isEmpty()) {
            var177 = null;
         } else {
            Object[] var178 = var28.b;
            var118 = var28.a;
            var177 = (PointF)var178[var28.i(com.nachofarm.runtime.c.TypeK.f(var28) + var118)];
         }

         if (var177 != null) {
            var37 = var177.x;
         } else {
            var37 = this.V;
         }

         if (var177 != null) {
            var52 = var177.y;
         } else {
            var52 = this.W;
         }

         this.p(var1, var37, var52, 11.0F, 5.0F, this.P);
         this.p(var1, var37, var52, 7.0F, 3.0F, -3233162);
      }

      this.l(var1, var19);
      this.h(var1, var19);
      this.f(var1, var19);
      var1.restore();
      if (var152) {
         var1.drawColor(1478703461);
      }

      this.d(var1, var19);
      var1.restore();
      var1.save();
      var1.translate(this.f0, 0.0F);
      var37 = this.e0;
      var1.scale(var37, var37);
      this.n(var1, var23, var152);
      var1.restore();
      if (!this.c0 && var19 - this.o0 >= 450L && var19 - this.p0 >= 700L && var19 - this.x0 >= 850L) {
         this.postInvalidateDelayed(125L);
      } else {
         this.postInvalidateOnAnimation();
      }
   }

   @Override
   public final void onSizeChanged(int var1, int var2, int var3, int var4) {
      float var7 = var1;
      float var5 = var7 / 960.0F;
      float var8 = var2;
      float var6 = Math.min(var5, var8 / 605.0F);
      var5 = var6;
      if (var6 < 0.001F) {
         var5 = 0.001F;
      }

      this.e0 = var5;
      var7 = (var7 - 960 * var5) / 2;
      var6 = var7;
      if (var7 < 0.0F) {
         var6 = 0.0F;
      }

      this.f0 = var6;
      var7 = var8 - 540 * var5;
      this.g0 = var7;
      this.h0 = var6 / var5;
      var6 = 72 * var5 + var7;
      var5 = var6;
      if (var6 < 1.0F) {
         var5 = 1.0F;
      }

      TileMode var9 = TileMode.CLAMP;
      this.i0 = new LinearGradient(0.0F, 0.0F, 0.0F, var5, -10311471, -465743, var9);
      this.j0 = new LinearGradient(0.0F, 0.0F, 0.0F, var5, -15128497, -9339742, var9);
   }

   @Override
   public final boolean onTouchEvent(MotionEvent var1) {
      int var9 = 0;
      com.nachofarm.runtime.k.TypeC.c(var1, "event");
      if (var1.getActionMasked() == 1) {
         float var5 = (var1.getX() - this.f0) / this.e0;
         float var2 = var1.getY() / this.e0;
         if (this.A.contains(var5, var2)) {
            this.v();
            super.performClick();
            return true;
         }

         boolean var10 = this.E.contains(var5, var2);
         RectF var13 = this.k;
         float var4 = this.l;
         if (var10) {
            com.nachofarm.runtime.b.TypeB var23 = new com.nachofarm.runtime.b.TypeB("Загон · познакомиться с котиками", new PointF(var4, var13.bottom + 18));
            TypeUpperC var36 = this.e;
            com.nachofarm.runtime.b.TypeB var37 = new com.nachofarm.runtime.b.TypeB("Кухня · приготовить начос", new PointF(var36.b, var36.c));
            TypeUpperC var42 = this.f;
            com.nachofarm.runtime.b.TypeB var43 = new com.nachofarm.runtime.b.TypeB("Прилавок · отдать заказ", new PointF(var42.b, var42.c));
            TypeUpperC var45 = this.x;
            com.nachofarm.runtime.b.TypeB var46 = new com.nachofarm.runtime.b.TypeB("Яблоневый сад · собрать яблоки", new PointF(var45.b, var45.c));
            TypeUpperC var49 = this.v;
            com.nachofarm.runtime.b.TypeB var50 = new com.nachofarm.runtime.b.TypeB("Сон-Центр · уложить котика спать", new PointF(var49.b, var49.c));
            TypeUpperC var54 = this.w;
            com.nachofarm.runtime.b.TypeB var55 = new com.nachofarm.runtime.b.TypeB("Пруд · поймать рыбку", new PointF(var54.b, var54.c));
            TypeUpperC var16 = this.s;
            com.nachofarm.runtime.b.TypeB var56 = new com.nachofarm.runtime.b.TypeB("Салон ухода · вычесать шерсть", new PointF(var16.b, var16.c));
            TypeUpperC var17 = this.u;
            com.nachofarm.runtime.b.TypeB var57 = new com.nachofarm.runtime.b.TypeB("Лавка · продать начос и купить товары", new PointF(var17.b, var17.c));
            TypeUpperC var18 = this.y;
            com.nachofarm.runtime.b.TypeB var19 = new com.nachofarm.runtime.b.TypeB("Пикник · провести время с котиком", new PointF(var18.b, var18.c));
            var18 = this.z;
            List<com.nachofarm.runtime.b.TypeB> var38 = com.nachofarm.runtime.c.TypeK.g(
               var23,
               var37,
               var43,
               var46,
               var50,
               var55,
               var56,
               var57,
               var19,
               new com.nachofarm.runtime.b.TypeB("Фотоуголок · сделать портрет", new PointF(var18.b, var18.c))
            );
            Context var24 = this.getContext();
            com.nachofarm.runtime.k.TypeC.b(var24, "getContext(...)");
            TypeP var25 = new TypeP(var24, "Куда идти?", "Выбери место, и герой пойдёт туда", false, 8);
            TypeP.b(var25, "Первые задания", null, false, new TypeV(this, 0), 6);
            TypeP.b(var25, "Повторить обучение", null, false, new TypeV(this, 3), 6);

            for (com.nachofarm.runtime.b.TypeB var47 : var38) {
               String var44 = (String)var47.a;
               PointF var51 = (PointF)var47.b;
               String var48 = com.nachofarm.runtime.q.TypeJ.j(var44);
               TypeP.b(var25, var48, com.nachofarm.runtime.q.TypeJ.h(var44), false, new TypeZ(this, var51, var48), 4);
            }

            this.u0 = var25.l();
            super.performClick();
            return true;
         }

         if (this.D.contains(var5, var2)) {
            this.u0 = (Dialog)this.b.a();
            super.performClick();
            return true;
         }

         if (this.C.contains(var5, var2)) {
            return true;
         }

         var2 = this.o() + this.h0 + var5;
         float var3 = (var1.getY() - this.g0) / this.e0;
         boolean touchedPlayer = Math.abs(var2 - this.q0) <= 22.0F
            && var3 <= this.r0 && this.r0 - 48.0F <= var3;

         FarmState var14 = this.a;
         var9 = var14.j;
         ArrayList var15 = this.o;
         if (var9 >= 0 && (this.B.contains(var5, var3) || touchedPlayer)) {
            this.w((TypeUpperC)var15.get(var14.j));
            super.performClick();
            return true;
         }

         float var31 = this.h0;
         float var30 = -var31;
         if (var5 <= var31 + 960.0F && var30 <= var5 && 34.0F <= var2) {
            var5 = 34;
            if (var2 <= this.g - var5 && 76.0F <= var3 && var3 <= 479.0F) {
               TypeUpperC var21 = null;
               for (Object item : this.F) {
                  TypeUpperC target = (TypeUpperC) item;
                  if (target.a.contains(var2, var3)) {
                     var21 = target;
                     break;
                  }
               }

               if (var21 == null) {
                  for (int i = var15.size() - 1; i >= 0; i--) {
                     TypeUpperC target = (TypeUpperC) var15.get(i);
                     int cat = target.e;
                     if (cat != var14.j && var14.o[cat] == 0L && target.a.contains(var2, var3)) {
                        var21 = target;
                        break;
                     }
                  }
               }

               PointF var11;
               if (var21 == null && Math.abs(var2 - var4) < 39.0F && Math.abs(var3 - var13.bottom) < 24.0F) {
                  var3 = var13.bottom;
                  if (var13.contains(this.T, this.U)) {
                     var2 = 19.0F;
                  } else {
                     var2 = -13.0F;
                  }

                  var11 = new PointF(var4, var3 + var2);
               } else {
                  if (var21 != null) {
                     var2 = var21.b;
                  }

                  if (var21 != null) {
                     var3 = var21.c;
                  }

                  var11 = new PointF(var2, var3);
               }

               if (this.A(var11, var21)) {
                  super.performClick();
               }
            }
         }
      }

      return true;
   }

   public final void p(Canvas var1, float var2, float var3, float var4, float var5, int var6) {
      Paint var7 = this.J;
      var7.setColor(var6);
      var1.drawOval(var2 - var4, var3 - var5, var4 + var2, var5 + var3, var7);
   }

   public final void q(Canvas var1, float var2, float var3, float var4, String var5, int var6, float var7) {
      float var8 = 2;
      var4 /= var8;
      var8 = 1.65F * var7 / var8;
      this.b(var1, var2 - var4, var3 - var8, var2 + var4, var3 + var8, var8, var6);
      z(this, var1, var5, var2, 0.34F * var7 + var3, var7, this.O, null, null, 448);
   }

   public final void r(Canvas var1, int var2, float... var3) {
      Path var8 = new Path();
      var8.moveTo(var3[0], var3[1]);
      int var5 = var3.length;
      byte var4 = 2;
      com.nachofarm.runtime.n.TypeC var9 = TypeB.e(2, var5);
      com.nachofarm.runtime.k.TypeC.c(var9, "<this>");
      if (var9.c <= 0) {
         var4 = -2;
      }

      label28: {
         int var7;
         label32: {
            int var6 = var9.a;
            var7 = (new com.nachofarm.runtime.n.TypeA(var6, var9.b, var4)).b;
            if (var4 > 0) {
               var5 = var6;
               if (var6 <= var7) {
                  break label32;
               }
            }

            if (var4 >= 0 || var7 > var6) {
               break label28;
            }

            var5 = var6;
         }

         while (true) {
            var8.lineTo(var3[var5], var3[var5 + 1]);
            if (var5 == var7) {
               break;
            }

            var5 += var4;
         }
      }

      var8.close();
      Paint var10 = this.J;
      var10.setColor(var2);
      var1.drawPath(var8, var10);
   }

   public final void u(String var1, long var2) {
      this.k0 = var1;
      this.l0 = 3200 + var2;
      this.m0 = this.T;
      this.n0 = this.U - 34;
      this.o0 = var2;
      this.c.a();
      this.invalidate();
   }

   public final void v() {
      FarmState var3 = this.a;
      com.nachofarm.runtime.n.TypeA var4 = new com.nachofarm.runtime.n.TypeC(0, var3.u.length - 1, 1);
      ArrayList var2 = new ArrayList();
      Iterator var10 = var4.iterator();

      while (true) {
         com.nachofarm.runtime.n.TypeB var5 = (com.nachofarm.runtime.n.TypeB)var10;
         if (!var5.c) {
            Context var8 = this.getContext();
            com.nachofarm.runtime.k.TypeC.b(var8, "getContext(...)");
            StringBuilder var11 = new StringBuilder("Портретов: ");
            var11.append(var2.size());
            var11.append('/');
            var11.append(CatCatalog.TOTAL_CATS);
            TypeP var9 = new TypeP(var8, "Фотоальбом", var11.toString(), false, 8);
            if (var2.isEmpty()) {
               var9.k("Здесь будут портреты. Приведи котика в фотоуголок на дальнем лугу.");
            } else {
               Iterator var7 = var2.iterator();

               while (var7.hasNext()) {
                  int var6 = ((Number)var7.next()).intValue();
                  TypeP.b(var9, s(var6), "Посмотреть портрет", false, new TypeX(this, var6, 4), 4);
               }
            }

            this.u0 = var9.l();
            return;
         }

         Object var12 = var5.next();
         int var1 = ((Number)var12).intValue();
         if (var3.u[var1]) {
            var2.add(var12);
         }
      }
   }

   public final void w(TypeUpperC var1) {
      int var2 = var1.e;
      String var18 = (String)CatCatalog.NAMES.get(CatCatalog.catalogIndex(var2));
      long var9 = System.currentTimeMillis();
      FarmState var20 = this.a;
      boolean var6;
      if (var20.j == var2) {
         var6 = true;
      } else {
         var6 = false;
      }

      int var3 = var20.m[var2];
      String var16;
      if (var6) {
         var16 = "Гуляет с тобой";
      } else if (var20.g[var2] > var9) {
         var16 = "Отдыхает после ухода";
      } else {
         var16 = "Отдыхает в своём домике";
      }

      boolean var7;
      if (CatCatalog.catalogIndex(var2) == 3) {
         var7 = true;
      } else {
         var7 = false;
      }

      com.nachofarm.runtime.d.TypeA var15 = TypeA.f;
      ArrayList var19 = new ArrayList(com.nachofarm.runtime.c.TypeL.h(var15));
      com.nachofarm.runtime.c.TypeC var21 = new com.nachofarm.runtime.c.TypeC(var15);

      while (true) {
         boolean var8 = var21.hasNext();
         String var17 = " · ";
         if (!var8) {
            String var34;
            if (var6) {
               var34 = "Проводить домой";
            } else {
               var34 = "Позвать на прогулку";
            }

            ArrayList var53 = new ArrayList(var19.size() + 1);
            var53.addAll(var19);
            var53.add(var34);
            Context var51 = this.getContext();
            com.nachofarm.runtime.k.TypeC.b(var51, "getContext(...)");
            StringBuilder var35 = new StringBuilder();
            var35.append(var16);
            var35.append(" · Дружба ");
            var35.append(var3);
            var35.append("/20");
            TypeP var52 = new TypeP(var51, var18, var35.toString(), false, 8);
            Iterator var36 = var53.iterator();
            var3 = 0;
            var16 = var17;

            for (Iterator var47 = var36; var47.hasNext(); var3++) {
               Object var37 = var47.next();
               if (var3 < 0) {
                  throw new ArithmeticException("Index overflow has happened.");
               }

               String var54 = (String)var37;
               String[] separators = new String[]{var16};
               com.nachofarm.runtime.k.TypeC.c(var54, "<this>");
               var18 = separators[0];
               List var39;
               if (var18.length() == 0) {
                  List var40 = Arrays.asList(separators);
                  com.nachofarm.runtime.k.TypeC.b(var40, "asList(...)");
                  com.nachofarm.runtime.p.TypeA var41 = new com.nachofarm.runtime.p.TypeA(
                     new com.nachofarm.runtime.q.TypeB(var54, 0, 2, new TypeI(var40, false))
                  );
                  ArrayList var49 = new ArrayList(com.nachofarm.runtime.c.TypeL.h(var41));
                  Iterator var55 = var41.iterator();

                  while (true) {
                     com.nachofarm.runtime.q.TypeA var56 = (com.nachofarm.runtime.q.TypeA)var55;
                     var39 = var49;
                     if (!var56.hasNext()) {
                        break;
                     }

                     com.nachofarm.runtime.n.TypeC var42 = (com.nachofarm.runtime.n.TypeC)var56.next();
                     int var26 = var42.b;
                     var49.add(var54.subSequence(var42.a, var26 + 1).toString());
                  }
               } else {
                  int var5 = com.nachofarm.runtime.q.TypeJ.f(var54, var18, 0, false);
                  if (var5 == -1) {
                     var39 = Collections.singletonList(var54.toString());
                     com.nachofarm.runtime.k.TypeC.b(var39, "singletonList(...)");
                  } else {
                     var39 = new ArrayList(2);
                     int var25 = 0;

                     do {
                        var39.add(var54.subSequence(var25, var5).toString());
                        var25 = var18.length() + var5;
                        if (var39.size() == 1) {
                           break;
                        }

                        var5 = com.nachofarm.runtime.q.TypeJ.f(var54, var18, var25, false);
                     } while (var5 != -1);

                     var39.add(var54.subSequence(var25, var54.length()).toString());
                  }
               }

               var18 = (String)var39.get(0);
               String var38;
               if (1 < var39.size()) {
                  var38 = (String)var39.get(1);
               } else {
                  var38 = null;
               }

               if (var3 == TypeA.f.a()) {
                  var8 = true;
               } else {
                  var8 = false;
               }

               var52.a(var18, var38, var8, new TypeUpperA(var3, this, var2, var7, var6, var1));
            }

            this.u0 = var52.l();
            return;
         }

         TypeA var29 = (TypeA)var21.next();
         if (var7 && var29 == TypeA.d) {
            var17 = "Поиграть в волейбол \ud83c\udfd0";
         } else {
            var17 = var29.a;
         }

         com.nachofarm.runtime.k.TypeC.c(var29, "care");
         long[] var22 = var20.n;
         int var4 = TypeA.f.a();
         long var13 = var22[var29.ordinal() + var4 * var2] - var9;
         long var11 = var13;
         if (var13 < 0L) {
            var11 = 0L;
         }

         var11 = t(var11);
         String var30;
         if (var3 >= 20) {
            var30 = var17.concat(" · лучшие друзья");
         } else if (var11 > 0L) {
            StringBuilder var31 = new StringBuilder();
            var31.append(var17);
            var31.append(" · через ");
            var31.append(var11);
            var31.append(" с");
            var30 = var31.toString();
         } else if (var29 == TypeA.e) {
            StringBuilder var32 = new StringBuilder();
            var32.append(var17);
            var32.append(" · ");
            var32.append(var20.q);
            var32.append(" в запасе");
            var30 = var32.toString();
         } else {
            var4 = var29.c;
            var30 = var17;
            if (var4 > 0) {
               StringBuilder var33 = new StringBuilder();
               var33.append(var17);
               var33.append(" · ");
               var33.append(var4);
               var33.append(" монеты");
               var30 = var33.toString();
            }
         }

         var19.add(var30);
      }
   }

   public final void x(int var1, boolean var2) {
      float var3 = this.getResources().getDisplayMetrics().density;
      ImageView var6 = new ImageView(this.getContext());
      var6.setImageBitmap((Bitmap)this.h.get(CatCatalog.catalogIndex(var1)));
      var6.setContentDescription(s(var1));
      var6.setBackgroundColor(-2233925);
      var6.setScaleType(ScaleType.FIT_CENTER);
      int var4 = (int)(14 * var3);
      var6.setPadding(var4, var4, var4, var4);
      var6.setLayoutParams(new LayoutParams(-1, Math.min((int)(175 * var3), this.getHeight() / 3)));
      Context var8 = this.getContext();
      com.nachofarm.runtime.k.TypeC.b(var8, "getContext(...)");
      String var7 = s(var1);
      String var5;
      if (var2) {
         var5 = "Фотоуголок";
      } else {
         var5 = "Фотоальбом";
      }

      TypeP var10 = new TypeP(var8, var7, var5, false, 8);
      var10.c(var6);
      if (var2 && !this.a.u[var1]) {
         TypeP.g(var10, "Сделать снимок", null, new TypeX(this, var1, 3), 6);
      } else {
         if (var2) {
            var5 = "Открыть альбом";
         } else {
            var5 = "К альбому";
         }

         TypeP.b(var10, var5, null, false, new TypeV(this, 4), 6);
      }

      this.u0 = var10.l();
   }

   public final void y(int var1, com.nachofarm.runtime.j.TypeA var2) {
      boolean var3 = false;
      com.nachofarm.runtime.k.TypeC.c(var2, "onFinish");
      List var6 = com.nachofarm.runtime.c.TypeK.g(
         new com.nachofarm.runtime.b.TypeB("Прогулка", "Коснись земли, и герой пойдёт туда. В меню «Куда идти?» можно выбрать место на ферме."),
         new com.nachofarm.runtime.b.TypeB("Котики", "Подойди к котику в загоне и коснись его. В меню можно погладить, поиграть или позвать на прогулку."),
         new com.nachofarm.runtime.b.TypeB(
            "Первое дело", "В «Куда идти?» есть список первых заданий. Начни с знакомства с котиком, а затем попробуй сделать портрет или выполнить заказ."
         )
      );
      com.nachofarm.runtime.b.TypeB var5 = (com.nachofarm.runtime.b.TypeB)var6.get(var1);
      String var4 = (String)var5.a;
      String var10 = (String)var5.b;
      if (var1 == com.nachofarm.runtime.c.TypeK.f(var6)) {
         var3 = true;
      }

      Context var8 = this.getContext();
      com.nachofarm.runtime.k.TypeC.b(var8, "getContext(...)");
      StringBuilder var7 = new StringBuilder("Обучение · шаг ");
      var7.append(1 + var1);
      var7.append(" из ");
      var7.append(var6.size());
      TypeP var11 = new TypeP(var8, var4, var7.toString(), false, 8);
      var11.k(var10);
      if (var3) {
         var4 = "На ферму";
      } else {
         var4 = "Дальше";
      }

      var11.f(var4, "Пропустить", var2, new TypeY(var3, var2, this, var1));
      var11.b.setOnCancelListener(new TypeM(var2));
      this.u0 = var11.l();
   }
}
