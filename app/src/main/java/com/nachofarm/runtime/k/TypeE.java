package com.nachofarm.runtime.k;

import com.nachofarm.game.FarmActivity;

public final class TypeE implements TypeA {
   @Override
   public final Class a() {
      return FarmActivity.class;
   }

   @Override
   public final boolean equals(Object var1) {
      boolean var2;
      if (var1 instanceof TypeE && FarmActivity.class.equals(FarmActivity.class)) {
         var2 = true;
      } else {
         var2 = false;
      }

      return var2;
   }

   @Override
   public final int hashCode() {
      return FarmActivity.class.hashCode();
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder();
      var1.append(FarmActivity.class.toString());
      var1.append(" (Kotlin reflection is not available)");
      return var1.toString();
   }
}
