package com.nachofarm.farm;

import android.view.View;
import android.view.View.AccessibilityDelegate;
import android.view.accessibility.AccessibilityNodeInfo;

public final class TypeN extends AccessibilityDelegate {
   @Override
   public final void onInitializeAccessibilityNodeInfo(View var1, AccessibilityNodeInfo var2) {
      com.nachofarm.runtime.k.TypeC.c(var1, "host");
      com.nachofarm.runtime.k.TypeC.c(var2, "info");
      super.onInitializeAccessibilityNodeInfo(var1, var2);
      var2.setClassName("android.widget.Button");
   }
}
