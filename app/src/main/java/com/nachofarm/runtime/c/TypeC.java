package com.nachofarm.runtime.c;

import java.util.Iterator;
import java.util.NoSuchElementException;

public class TypeC implements Iterator {
   public int a;
   public final TypeF b;

   public TypeC(TypeF var1) {
      this.b = var1;
   }

   @Override
   public final boolean hasNext() {
      boolean var1;
      if (this.a < this.b.a()) {
         var1 = true;
      } else {
         var1 = false;
      }

      return var1;
   }

   @Override
   public final Object next() {
      if (this.hasNext()) {
         int var1 = this.a++;
         return this.b.get(var1);
      } else {
         throw new NoSuchElementException();
      }
   }

   @Override
   public final void remove() {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
