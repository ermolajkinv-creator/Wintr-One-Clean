package com.nachofarm.farm;

import android.app.Activity;
import android.content.SharedPreferences;
import android.media.MediaPlayer;
import android.media.AudioAttributes.Builder;
import android.net.Uri;
import android.widget.Toast;

public final class TypeS {
   public final Activity a;
   public final SharedPreferences b;
   public Uri c;
   public boolean d;
   public boolean e;
   public boolean f;
   public MediaPlayer g;

   public TypeS(Activity var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "activity");
      this.a = var1;
      SharedPreferences var2 = var1.getSharedPreferences("music", 0);
      this.b = var2;
      Uri var4 = null;
      String var3 = var2.getString("track", null);
      if (var3 != null) {
         var4 = Uri.parse(var3);
      }

      this.c = var4;
      this.d = var2.getBoolean("playing", false);
   }

   public final void a() {
      MediaPlayer var1 = this.g;
      if (var1 != null) {
         var1.release();
      }

      this.g = null;
      this.f = false;
      this.d = false;
      this.b.edit().putBoolean("playing", false).apply();
      Toast.makeText(this.a, "Не удалось открыть MP3. Выбери другой файл.", 1).show();
   }

   public final void b() {
      Uri var2 = this.c;
      if (var2 != null) {
         if (this.e && this.d) {
            MediaPlayer var1 = this.g;
            if (var1 != null) {
               if (this.f) {
                  var1.start();
               }

               return;
            }

            var1 = new MediaPlayer();
            this.g = var1;

            try {
               Builder var3 = new Builder();
               var1.setAudioAttributes(var3.setUsage(14).setContentType(2).build());
               var1.setDataSource(this.a, var2);
               TypeQ var6 = new TypeQ(this);
               var1.setOnPreparedListener(var6);
               TypeR var7 = new TypeR(this);
               var1.setOnErrorListener(var7);
               var1.prepareAsync();
            } catch (Exception var4) {
               this.a();
            }
         }
      }
   }
}
