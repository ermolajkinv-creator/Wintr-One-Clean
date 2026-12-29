package com.nachofarm.farm;

import android.content.Context;
import android.view.View.MeasureSpec;
import android.view.ViewGroup.LayoutParams;
import android.widget.FrameLayout;
import com.nachofarm.runtime.c.TypeB;

public final class TypeO extends FrameLayout {
   public final TypeP a;
   public final boolean b;

   public TypeO(TypeP var1, boolean var2, Context var3) {
      super(var3);
      this.a = var1;
      this.b = var2;
   }

   @Override
   public final void onMeasure(int var1, int var2) {
      int var5 = MeasureSpec.getSize(var1);
      int var4 = MeasureSpec.getSize(var2);
      TypeP var7 = this.a;
      int var3;
      if (var5 < var7.h(360)) {
         var3 = var7.h(12);
      } else {
         var3 = var7.h(24);
      }

      var4 = TypeB.b(var4 / 12, var7.h(10), var7.h(36));
      this.setPadding(var3, var4, var3, var4);
      android.view.ViewGroup.LayoutParams var6 = var7.e.getLayoutParams();
      int var10;
      if (this.b) {
         var10 = 620;
      } else {
         var10 = 460;
      }

      var10 = Math.min(var5 - var3 * 2, var7.h(var10));
      var3 = var10;
      if (var10 < 1) {
         var3 = 1;
      }

      var6.width = var3;
      super.onMeasure(var1, var2);
   }
}
