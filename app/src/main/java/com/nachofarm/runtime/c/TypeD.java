package com.nachofarm.runtime.c;

import java.util.ListIterator;
import java.util.NoSuchElementException;

public final class TypeD extends TypeC implements ListIterator {
   public final TypeF c;

   public TypeD(TypeF var1, int var2) {
      super(var1);
      this.c = var1;
      int var3 = var1.a();
      if (var2 >= 0 && var2 <= var3) {
         super.a = var2;
      } else {
         StringBuilder var4 = new StringBuilder("index: ");
         var4.append(var2);
         var4.append(", size: ");
         var4.append(var3);
         throw new IndexOutOfBoundsException(var4.toString());
      }
   }

   @Override
   public final void add(Object var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean hasPrevious() {
      boolean var1;
      if (super.a > 0) {
         var1 = true;
      } else {
         var1 = false;
      }

      return var1;
   }

   @Override
   public final int nextIndex() {
      return super.a;
   }

   @Override
   public final Object previous() {
      if (this.hasPrevious()) {
         int var1 = super.a - 1;
         super.a = var1;
         return this.c.get(var1);
      } else {
         throw new NoSuchElementException();
      }
   }

   @Override
   public final int previousIndex() {
      return super.a - 1;
   }

   @Override
   public final void set(Object var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
