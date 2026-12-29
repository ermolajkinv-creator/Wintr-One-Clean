package com.nachofarm.runtime.k;

import java.io.Serializable;

public abstract class TypeD implements Serializable {
   @Override
   public final String toString() {
      TypeG.a.getClass();
      String var2 = this.getClass().getGenericInterfaces()[0].toString();
      String var1 = var2;
      if (var2.startsWith("kotlin.jvm.functions.")) {
         var1 = var2.substring(21);
      }

      TypeC.b(var1, "renderLambdaToString(...)");
      return var1;
   }
}
