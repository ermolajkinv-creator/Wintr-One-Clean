package com.nachofarm.farm;

import android.app.Dialog;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.TextView;

// $VF: synthetic class
public final class TypeT implements OnClickListener {
   public final int a;
   public final Object b;

   // $VF: synthetic method
   public TypeT(int var1, Object var2) {
      this.a = var1;
      this.b = var2;
   }

   @Override
   public final void onClick(View var1) {
      switch (this.a) {
         case 0:
            TypeU var3 = (TypeU)this.b;
            FarmState var5 = var3.b;
            int var2 = var5.i;
            String var6;
            if (var2 == 0) {
               var6 = "Сначала собери начос у салона.";
            } else {
               var2 *= 4;
               var5.d += var2;
               var5.i = 0;
               StringBuilder var7 = new StringBuilder("Начос проданы! +");
               var7.append(var2);
               var7.append(" монет.");
               var6 = var7.toString();
            }

            TextView var4 = var3.i;
            var4.setText(var6);
            var4.setVisibility(0);
            var3.c.a();
            var3.c();
            return;
         default:
            ((Dialog)this.b).dismiss();
      }
   }
}
