package com.nachofarm.game;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build.VERSION;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager.LayoutParams;
import com.nachofarm.farm.CatCatalog;
import com.nachofarm.farm.FarmState;
import com.nachofarm.farm.FarmView;
import com.nachofarm.farm.TypeA;
import com.nachofarm.farm.TypeC;
import com.nachofarm.farm.TypeE;
import com.nachofarm.farm.TypeF;
import com.nachofarm.farm.TypeG;
import com.nachofarm.farm.TypeH;
import com.nachofarm.farm.TypeS;
import com.nachofarm.runtime.b.TypeB;
import com.nachofarm.runtime.b.TypeD;

public final class FarmActivity extends Activity {
   public static final int d = 0;
   public final TypeD a = new TypeD(new TypeE(1, this));
   public final int b = 41;
   public final TypeD c = new TypeD(new TypeE(2, this));

   public final SharedPreferences a() {
      return (SharedPreferences)this.c.a();
   }

   public final void b() {
      if (VERSION.SDK_INT >= 30) {
         WindowInsetsController var1 = com.nachofarm.farm.TypeD.b(this.getWindow());
         if (var1 != null) {
            com.nachofarm.farm.TypeD.c(var1);
            com.nachofarm.farm.TypeD.d(var1, com.nachofarm.farm.TypeD.a());
         }
      } else {
         this.getWindow().getDecorView().setSystemUiVisibility(4102);
      }
   }

   @Override
   public final void onActivityResult(int var1, int var2, Intent var3) {
      super.onActivityResult(var1, var2, var3);
      if (var1 == this.b && var2 == -1 && var3 != null) {
         TypeS var6 = (TypeS)this.a.a();
         var6.getClass();
         Uri var7 = var3.getData();
         if (var7 != null) {
            ContentResolver var9 = var6.a.getContentResolver();

            boolean var4;
            label41: {
               try {
                  var9.takePersistableUriPermission(var7, 1);
               } catch (SecurityException var11) {
                  var4 = false;
                  break label41;
               }

               var4 = true;
            }

            SharedPreferences var8 = var6.b;
            Object var5 = null;
            String var12 = var8.getString("track", null);
            Uri var13;
            if (var12 != null) {
               var13 = Uri.parse(var12);
            } else {
               var13 = null;
            }

            if (var13 != null && !var13.equals(var7)) {
               try {
                  var9.releasePersistableUriPermission(var13, 1);
               } catch (SecurityException var10) {
               }
            }

            MediaPlayer var14 = var6.g;
            if (var14 != null) {
               var14.release();
            }

            var6.g = null;
            var6.f = false;
            var6.c = var7;
            var6.d = true;
            Editor var16 = var8.edit();
            String var15 = (String)var5;
            if (var4) {
               var15 = var7.toString();
            }

            var16.putString("track", var15).putBoolean("playing", var4).apply();
            var6.b();
         }
      }
   }

   @Override
   public final void onCreate(Bundle var1) {
      super.onCreate(var1);
      this.getWindow().getDecorView().setBackgroundColor(Color.rgb(111, 155, 93));
      if (VERSION.SDK_INT >= 28) {
         Window var31 = this.getWindow();
         LayoutParams var24 = this.getWindow().getAttributes();
         TypeC.a(var24);
         var31.setAttributes(var24);
      }

      long var14 = System.currentTimeMillis();
      var14 = this.a().getLong("dayStartedAt", var14);
      if (!this.a().contains("dayStartedAt")) {
         this.a().edit().putLong("dayStartedAt", var14).apply();
      }

      boolean var13 = this.a().contains("followingCatId");
      int var2 = -1;
      TypeB var33;
      if (var13) {
         int var4 = CatCatalog.TOTAL_CATS;
         long[] var25 = new long[var4];

         for (int var3 = 0; var3 < var4; var3++) {
            SharedPreferences var32 = this.a();
            StringBuilder var66 = new StringBuilder("catTrim");
            var66.append(CatCatalog.saveId(var3));
            var25[var3] = var32.getLong(var66.toString(), 0L);
         }

         var33 = new TypeB(var25, CatCatalog.restoreId(this.a().getInt("followingCatId", -1)));
      } else {
         long[] var34 = new long[CatCatalog.TOTAL_CATS];
         if (this.a().contains("pairedFollowing")) {
            for (int var47 = 0; var47 < 26; var47++) {
               int var55;
               if (var47 >= 0 && var47 < 26) {
                  var55 = var47 / 13;
                  var55 = CatCatalog.NAMES.size() * var55 + var47 % 13;
               } else {
                  var55 = -1;
               }

               SharedPreferences var67 = this.a();
               StringBuilder var72 = new StringBuilder("pairedTrim");
               var72.append(var47);
               var34[var55] = var67.getLong(var72.toString(), 0L);
            }

            int var57 = this.a().getInt("pairedFollowing", -1);
            int var48 = var2;
            if (var57 >= 0) {
               var48 = var2;
               if (var57 < 26) {
                  var2 = var57 / 13;
                  var48 = CatCatalog.NAMES.size() * var2 + var57 % 13;
               }
            }

            var33 = new TypeB(var34, var48);
         } else {
            for (int var41 = 0; var41 < 28; var41++) {
               int var49 = CatCatalog.fromLegacyIndex(var41);
               long var16 = var34[var49];
               SharedPreferences var73 = this.a();
               StringBuilder var68 = new StringBuilder("trim");
               var68.append(var41);
               var34[var49] = Math.max(var16, var73.getLong(var68.toString(), 0L));
            }

            var33 = new TypeB(var34, CatCatalog.fromLegacyIndex(this.a().getInt("following", -1)));
         }
      }

      long[] var74 = (long[])var33.a;
      int var6 = ((Number)var33.b).intValue();
      long[] var26 = new long[6];

      for (int var42 = 0; var42 < 6; var42++) {
         SharedPreferences var35 = this.a();
         StringBuilder var69 = new StringBuilder("plot");
         var69.append(var42);
         var26[var42] = var35.getLong(var69.toString(), 0L);
      }

      int var9 = this.a().getInt("corn", 0);
      int var10 = this.a().getInt("chips", 0);
      int var8 = this.a().getInt("coins", 0);
      int var11 = this.a().getInt("delivered", 0);
      long var20 = this.a().getLong("boost", 0L);
      int var5 = this.a().getInt("salonNachos", 0);
      int var7 = this.a().getInt("catNachos", 0);
      long var22 = this.a().getLong("speedUntil", 0L);
      var13 = this.a().getBoolean("doubleTrim", false);
      int var50 = CatCatalog.TOTAL_CATS;
      int[] var36 = new int[var50];

      for (int var43 = 0; var43 < var50; var43++) {
         SharedPreferences var70 = this.a();
         StringBuilder var27 = new StringBuilder("friendship");
         var27.append(CatCatalog.saveId(var43));
         var36[var43] = var70.getInt(var27.toString(), 0);
      }

      var2 = CatCatalog.TOTAL_CATS;
      var50 = TypeA.f.a() * var2;
      long[] var71 = new long[var50];
      int var58 = 0;
      var2 = var5;

      while (var58 < var50) {
         com.nachofarm.runtime.d.TypeA var29 = TypeA.f;
         var5 = CatCatalog.saveId(var58 / var29.a());
         SharedPreferences var75 = this.a();
         StringBuilder var28 = new StringBuilder("care");
         var28.append(var5);
         var28.append('_');
         var28.append(var58 % var29.a());
         var71[var58] = var75.getLong(var28.toString(), 0L);
         var58++;
      }

      var58 = CatCatalog.TOTAL_CATS;
      long[] var76 = new long[var58];

      for (int var52 = 0; var52 < var58; var52++) {
         SharedPreferences var77 = this.a();
         StringBuilder var79 = new StringBuilder("nap");
         var79.append(CatCatalog.saveId(var52));
         var76[var52] = var77.getLong(var79.toString(), 0L);
      }

      int var12 = this.a().getInt("fish", 0);
      var5 = this.a().getInt("apples", 0);
      long var18 = this.a().getLong("fishingReadyAt", 0L);
      long var65 = this.a().getLong("orchardReadyAt", 0L);
      var58 = CatCatalog.TOTAL_CATS;
      boolean[] var80 = new boolean[var58];

      for (int var53 = 0; var53 < var58; var53++) {
         SharedPreferences var78 = this.a();
         StringBuilder var30 = new StringBuilder("portrait");
         var30.append(CatCatalog.saveId(var53));
         var80[var53] = var78.getBoolean(var30.toString(), false);
      }

      FarmState var37 = new FarmState(
         var26,
         var9,
         var10,
         var8,
         var11,
         var20,
         var74,
         var2,
         var7,
         var6,
         var22,
         var13,
         var36,
         var71,
         var76,
         var14,
         var12,
         var5,
         var18,
         var65,
         var80,
         this.a().getBoolean("welcomeRewardClaimed", false)
      );
      FarmView var38 = new FarmView(this, var37, new TypeH(this), new TypeF(this, var37, 0));
      farm = new com.nachofarm.farm.FarmDisplay(this, var38);
      this.setContentView(farm);
      this.b();
      if (!this.a().getBoolean("introSeen", false)) {
         var38.post(new TypeG(var38, this, 0));
      }
   }

   private com.nachofarm.farm.FarmDisplay farm;

   @Override public void onBackPressed() {
      if (!farm.back()) super.onBackPressed();
   }
   @Override protected void onResume() {
      super.onResume();
      farm.resumeScene();
   }
   @Override protected void onPause() {
      farm.pauseScene();
      super.onPause();
   }

   @Override
   public final void onDestroy() {
      TypeS var1 = (TypeS)this.a.a();
      MediaPlayer var2 = var1.g;
      if (var2 != null) {
         var2.release();
      }

      var1.g = null;
      var1.f = false;
      super.onDestroy();
   }

   @Override
   public final void onStart() {
      super.onStart();
      TypeS var1 = (TypeS)this.a.a();
      var1.e = true;
      var1.b();
   }

   @Override
   public final void onStop() {
      TypeS var1 = (TypeS)this.a.a();
      var1.e = false;
      if (var1.f) {
         MediaPlayer var2 = var1.g;
         if (var2 != null) {
            var2.pause();
         }
      }

      super.onStop();
   }

   @Override
   public final void onWindowFocusChanged(boolean var1) {
      super.onWindowFocusChanged(var1);
      if (var1) {
         this.b();
      }
   }
}
