package com.nachofarm.runtime.n;

import java.util.Iterator;
import java.util.NoSuchElementException;

public final class TypeB implements Iterator {
   public final int a;
   public final int b;
   public boolean c;
   public int d;

   public TypeB(int var1, int var2, int var3) {
      this.a = var3;
      this.b = var2;
      boolean var4 = false;
      if (var3 > 0 ? var1 <= var2 : var1 >= var2) {
         var4 = true;
      }

      this.c = var4;
      if (!var4) {
         var1 = var2;
      }

      this.d = var1;
   }

   @Override
   public final boolean hasNext() {
      return this.c;
   }

   @Override
   public final Object next() {
      int var1 = this.d;
      if (var1 == this.b) {
         if (!this.c) {
            throw new NoSuchElementException();
         }

         this.c = false;
      } else {
         this.d = this.a + var1;
      }

      return var1;
   }

   @Override
   public final void remove() {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
