package com.nachofarm.farm;

import android.database.Cursor;
import android.net.Uri;
import com.nachofarm.game.FarmActivity;
import java.io.Serializable;

// $VF: synthetic class
public final class TypeH implements com.nachofarm.runtime.j.TypeA, Serializable {
   public transient TypeH a;
   public final FarmActivity b;
   public final boolean c;
   public final int d;

   public TypeH(FarmActivity var1) {
      this.b = var1;
      this.c = false;
      this.d = 0;
   }

   @Override
   public final Object a() {
      FarmActivity activity = this.b;
      TypeS music = (TypeS) activity.a.a();
      Uri selected = music.c;
      String name = null;
      if (selected != null) {
         try (Cursor metadata = music.a.getContentResolver().query(selected, new String[]{"_display_name"}, null, null, null)) {
            if (metadata != null && metadata.moveToFirst()) {
               name = metadata.getString(0);
            }
         } catch (Throwable ignored) {
            name = null;
         }
         if (name == null) name = "Выбранный MP3";
      }
      TypeP dialog = new TypeP(music.a, "Музыка", null, false, 12);
      dialog.k(name == null ? "Выбери MP3 с телефона." : name);
      TypeP.b(dialog, name == null ? "Выбрать MP3" : "Заменить MP3", null, true, new TypeE(3, activity), 2);
      if (selected != null) {
         TypeP.b(dialog, music.d ? "Пауза" : "Играть", null, false, new TypeE(4, music), 6);
      }
      return dialog.l();
   }

   public final com.nachofarm.runtime.k.TypeA b() {
      return this.c ? new com.nachofarm.runtime.k.TypeE() : new com.nachofarm.runtime.k.TypeB();
   }

   @Override
   public final boolean equals(Object other) {
      if (this == other) return true;
      if (!(other instanceof TypeH)) return false;
      TypeH callback = (TypeH) other;
      return this.d == callback.d && this.b.equals(callback.b) && this.b().equals(callback.b());
   }

   @Override
   public final int hashCode() {
      this.b();
      return (this.b().hashCode() * 31 + 1529755131) * 31 - 19037003;
   }

   @Override
   public final String toString() {
      TypeH var2 = this.a;
      TypeH var1 = var2;
      if (var2 == null) {
         com.nachofarm.runtime.k.TypeG.a.getClass();
         this.a = this;
         var1 = this;
      }

      return var1 != this ? var1.toString() : "function openMusic (Kotlin reflection is not available)";
   }
}
