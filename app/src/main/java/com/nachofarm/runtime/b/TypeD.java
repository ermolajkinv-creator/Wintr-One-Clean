package com.nachofarm.runtime.b;

import java.io.Serializable;

public final class TypeD implements Serializable {
   public com.nachofarm.runtime.j.TypeA a;
   public volatile Object b;
   public final Object c;

   public TypeD(com.nachofarm.runtime.j.TypeA var1) {
      this.a = var1;
      this.b = TypeE.b;
      this.c = this;
   }

   public final Object a() {
      Object value = b;
      if (value != TypeE.b) return value;
      synchronized (c) {
         value = b;
         if (value == TypeE.b) {
            if (a == null) {
               NullPointerException error = new NullPointerException();
               com.nachofarm.runtime.k.TypeC.d(error);
               throw error;
            }
            value = a.a();
            b = value;
            a = null;
         }
         return value;
      }
   }

   @Override
   public final String toString() {
      String var1;
      if (this.b != TypeE.b) {
         var1 = String.valueOf(this.a());
      } else {
         var1 = "Lazy value not initialized yet.";
      }

      return var1;
   }
}
