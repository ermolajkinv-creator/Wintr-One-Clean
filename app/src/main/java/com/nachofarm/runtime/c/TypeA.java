package com.nachofarm.runtime.c;

public final class TypeA extends com.nachofarm.runtime.k.TypeD implements com.nachofarm.runtime.j.TypeL {
   public final TypeF a;

   public TypeA(TypeF var1) {
      this.a = var1;
   }

   @Override
   public final String b(Object var1) {
      if (var1 == this.a) {
         var1 = "(this Collection)";
      } else {
         var1 = String.valueOf(var1);
      }

      return (String) var1;
   }
}
