package com.nachofarm.farm;

import android.media.MediaPlayer;
import android.media.MediaPlayer.OnErrorListener;

// $VF: synthetic class
public final class TypeR implements OnErrorListener {
   public final TypeS a;

   // $VF: synthetic method
   public TypeR(TypeS var1) {
      this.a = var1;
   }

   @Override
   public final boolean onError(MediaPlayer var1, int var2, int var3) {
      TypeS var4 = this.a;
      if (var4.g == var1) {
         var4.a();
      }

      return true;
   }
}
