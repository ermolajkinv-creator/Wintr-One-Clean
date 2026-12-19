package com.nachofarm.farm;

import android.media.MediaPlayer;
import android.media.MediaPlayer.OnPreparedListener;

// $VF: synthetic class
public final class TypeQ implements OnPreparedListener {
   public final TypeS a;

   // $VF: synthetic method
   public TypeQ(TypeS var1) {
      this.a = var1;
   }

   @Override
   public final void onPrepared(MediaPlayer var1) {
      TypeS var2 = this.a;
      if (var2.g == var1) {
         var2.f = true;
         var1.setLooping(true);
         if (var2.d && var2.e) {
            var1.start();
         }
      }
   }
}
