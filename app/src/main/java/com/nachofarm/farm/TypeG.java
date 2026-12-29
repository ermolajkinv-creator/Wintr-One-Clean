package com.nachofarm.farm;

import com.nachofarm.game.FarmActivity;

// $VF: synthetic class
public final class TypeG implements Runnable {
   public final int a;
   public final FarmView b;
   public final Object c;

   // $VF: synthetic method
   public TypeG(FarmView var1, Object var2, int var3) {
      this.a = var3;
      this.b = var1;
      this.c = var2;
   }

   @Override
   public final void run() {
      Object var3 = this.c;
      FarmView var2 = this.b;
      switch (this.a) {
         case 0:
            int var1 = FarmActivity.d;
            if (var2.isAttachedToWindow()) {
               FarmActivity var4 = (FarmActivity)var3;
               if (!var4.isFinishing()) {
                  var2.y(0, new TypeE(0, var4));
               }
            }

            return;
         default:
            if (var2.isAttachedToWindow()) {
               var2.w((TypeUpperC)var3);
            }
      }
   }
}
