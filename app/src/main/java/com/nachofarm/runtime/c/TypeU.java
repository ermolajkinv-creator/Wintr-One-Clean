package com.nachofarm.runtime.c;

import java.util.List;
import java.util.ListIterator;

public final class TypeU implements ListIterator {
   public final int a;
   public final ListIterator b;
   public final List c;

   public TypeU(TypeV var1, int var2) {
      this.a = 0;
      this.c = var1;
      this.b = var1.a.listIterator(TypeJ.k(var1, var2));
   }

   public TypeU(TypeW var1, int var2) {
      this.a = 1;
      this.c = var1;
      this.b = var1.a.listIterator(TypeJ.k(var1, var2));
   }

   @Override
   public final void add(Object var1) {
      switch (this.a) {
         case 0:
            ListIterator var2 = this.b;
            var2.add(var1);
            var2.previous();
            return;
         default:
            throw new UnsupportedOperationException("Operation is not supported for read-only collection");
      }
   }

   @Override
   public final boolean hasNext() {
      switch (this.a) {
         case 0:
            return this.b.hasPrevious();
         default:
            return this.b.hasPrevious();
      }
   }

   @Override
   public final boolean hasPrevious() {
      switch (this.a) {
         case 0:
            return this.b.hasNext();
         default:
            return this.b.hasNext();
      }
   }

   @Override
   public final Object next() {
      switch (this.a) {
         case 0:
            return this.b.previous();
         default:
            return this.b.previous();
      }
   }

   @Override
   public final int nextIndex() {
      switch (this.a) {
         case 0:
            int var2 = this.b.previousIndex();
            return TypeK.f((TypeV)this.c) - var2;
         default:
            int var1 = this.b.previousIndex();
            return TypeK.f((TypeW)this.c) - var1;
      }
   }

   @Override
   public final Object previous() {
      switch (this.a) {
         case 0:
            return this.b.next();
         default:
            return this.b.next();
      }
   }

   @Override
   public final int previousIndex() {
      switch (this.a) {
         case 0:
            int var2 = this.b.nextIndex();
            return TypeK.f((TypeV)this.c) - var2;
         default:
            int var1 = this.b.nextIndex();
            return TypeK.f((TypeW)this.c) - var1;
      }
   }

   @Override
   public final void remove() {
      switch (this.a) {
         case 0:
            this.b.remove();
            return;
         default:
            throw new UnsupportedOperationException("Operation is not supported for read-only collection");
      }
   }

   @Override
   public final void set(Object var1) {
      switch (this.a) {
         case 0:
            this.b.set(var1);
            return;
         default:
            throw new UnsupportedOperationException("Operation is not supported for read-only collection");
      }
   }
}
