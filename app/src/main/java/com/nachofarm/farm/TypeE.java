package com.nachofarm.farm;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.media.MediaPlayer;
import android.widget.Toast;
import com.nachofarm.game.FarmActivity;

// $VF: synthetic class
public final class TypeE implements com.nachofarm.runtime.j.TypeA {
   public final int a;
   public final Object b;

   // $VF: synthetic method
   public TypeE(int var1, Object var2) {
      this.a = var1;
      this.b = var2;
   }

   @Override
   public final Object a() {
      Object var2 = this.b;
      switch (this.a) {
         case 0:
            int var7 = FarmActivity.d;
            ((FarmActivity)var2).a().edit().putBoolean("introSeen", true).apply();
            return com.nachofarm.runtime.b.TypeE.c;
         case 1:
            int var6 = FarmActivity.d;
            return new TypeS((FarmActivity)var2);
         case 2:
            int var5 = FarmActivity.d;
            return ((FarmActivity)var2).getSharedPreferences("farm", 0);
         case 3:
            FarmActivity var10 = (FarmActivity)var2;
            int var1 = FarmActivity.d;
            Intent var3 = new Intent("android.intent.action.OPEN_DOCUMENT");
            var3.addCategory("android.intent.category.OPENABLE");
            var3.setType("audio/*");
            var3.addFlags(65);

            try {
               var10.startActivityForResult(var3, var10.b);
            } catch (ActivityNotFoundException var4) {
               Toast.makeText(var10, "На устройстве нет приложения для выбора файла.", 1).show();
            }

            return com.nachofarm.runtime.b.TypeE.c;
         default:
            TypeS var8 = (TypeS)var2;
            var8.d ^= true;
            var8.b.edit().putBoolean("playing", var8.d).apply();
            if (var8.d) {
               var8.b();
            } else if (var8.f) {
               MediaPlayer var9 = var8.g;
               if (var9 != null) {
                  var9.pause();
               }
            }

            return com.nachofarm.runtime.b.TypeE.c;
      }
   }
}
