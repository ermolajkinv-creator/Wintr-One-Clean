package com.nachofarm.farm;

import android.view.View;
import android.view.View.OnClickListener;

// $VF: synthetic class
public final class TypeJ implements OnClickListener {
   public final int a;
   public final TypeP b;

   // $VF: synthetic method
   public TypeJ(TypeP var1, int var2) {
      this.a = var2;
      this.b = var1;
   }

   @Override
   public final void onClick(View var1) {
      switch (this.a) {
         case 0:
            this.b.b.cancel();
            return;
         default:
            this.b.b.cancel();
      }
   }
}
