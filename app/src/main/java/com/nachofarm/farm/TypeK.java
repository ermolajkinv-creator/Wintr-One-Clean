package com.nachofarm.farm;

import android.view.View;
import android.view.View.OnClickListener;
import android.widget.TextView;
import com.nachofarm.runtime.n.TypeB;
import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;

// $VF: synthetic class
public final class TypeK implements OnClickListener {
   public final int a;
   public final Object b;
   public final Object c;

   // $VF: synthetic method
   public TypeK(Object var1, Object var2, int var3) {
      this.a = var3;
      this.b = var1;
      this.c = var2;
   }

   @Override
   public final void onClick(View var1) {
      switch (this.a) {
         case 0:
            ((TypeP)this.b).b.dismiss();
            ((com.nachofarm.runtime.j.TypeA)this.c).a();
            return;
         case 1:
            ((TypeP)this.b).b.dismiss();
            ((com.nachofarm.runtime.j.TypeA)this.c).a();
            return;
         case 2:
            ((TypeP)this.b).b.dismiss();
            ((com.nachofarm.runtime.j.TypeA)this.c).a();
            return;
         default:
            TypeU var10 = (TypeU)this.b;
            long var7 = System.currentTimeMillis();
            FarmState var11 = var10.b;
            var11.getClass();
            TypeUpperG var9 = (TypeUpperG)this.c;
            int var2 = var11.d;
            String var14 = " монет.";
            int var3 = var9.b;
            String var16;
            if (var2 < var3) {
               StringBuilder var15 = new StringBuilder("Нужно ещё ");
               var15.append(var3 - var11.d);
               var15.append(" монет.");
               var16 = var15.toString();
            } else {
               label76: {
                  var2 = var9.ordinal();
                  String var18;
                  if (var2 != 0) {
                     if (var2 != 1) {
                        if (var2 != 2) {
                           if (var2 != 3) {
                              if (var2 != 4) {
                                 throw new com.nachofarm.runtime.b.TypeA();
                              }

                              long[] var17 = var11.g;
                              int var4 = var17.length;
                              var2 = 0;

                              while (true) {
                                 if (var2 >= var4) {
                                    var16 = "Все котики уже отдохнули.";
                                    break label76;
                                 }

                                 if (var17[var2] > var7) {
                                    Arrays.fill(var17, 0, var17.length, 0L);
                                    break;
                                 }

                                 var2++;
                              }
                           } else {
                              var11.b += 6;
                           }
                        } else {
                           if (var11.l) {
                              var16 = "Бонус к следующей стрижке уже куплен.";
                              break label76;
                           }

                           var11.l = true;
                        }

                        var18 = " монет.";
                     } else {
                        String var22 = var14;
                        if (var11.f <= var7) {
                           long[] var13 = var11.a;
                           Iterator var12 = new com.nachofarm.runtime.n.TypeC(0, 5, 1).iterator();

                           while (true) {
                              var22 = var14;
                              if (!((TypeB)var12).c) {
                                 break;
                              }

                              TypeB var23 = (TypeB)var12;
                              var2 = var23.d;
                              if (var2 == var23.b) {
                                 if (!var23.c) {
                                    throw new NoSuchElementException();
                                 }

                                 var23.c = false;
                              } else {
                                 var23.d = var23.a + var2;
                              }

                              long var5 = var13[var2];
                              if (var5 > var7) {
                                 var13[var2] = (var5 - var7) / 2 + var7;
                              }
                           }
                        }

                        var18 = var22;
                        var11.f = Math.max(var7, var11.f) + 60000;
                     }
                  } else {
                     var18 = " монет.";
                     var11.k = Math.max(var7, var11.k) + 90000;
                  }

                  var11.d -= var3;
                  StringBuilder var24 = new StringBuilder("Куплено! −");
                  var24.append(var3);
                  var24.append(var18);
                  var16 = var24.toString();
               }
            }

            TextView var25 = var10.i;
            var25.setText(var16);
            var25.setVisibility(0);
            var10.c.a();
            var10.c();
      }
   }
}
