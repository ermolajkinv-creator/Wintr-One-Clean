package com.nachofarm.farm;

import android.content.DialogInterface;
import android.content.DialogInterface.OnCancelListener;

// $VF: synthetic class
public final class TypeM implements OnCancelListener {
   public final com.nachofarm.runtime.j.TypeA a;

   // $VF: synthetic method
   public TypeM(com.nachofarm.runtime.j.TypeA var1) {
      this.a = var1;
   }

   @Override
   public final void onCancel(DialogInterface var1) {
      this.a.a();
   }
}
