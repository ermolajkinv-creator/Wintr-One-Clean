package com.nachofarm.runtime.c;

import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;

public abstract class TypeF implements List, Collection {
   public abstract int a();

   @Override
   public final void add(int var1, Object var2) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean add(Object var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean addAll(int var1, Collection var2) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean addAll(Collection var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final void clear() {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public boolean contains(Object var1) {
      boolean var2 = this.isEmpty();
      boolean var3 = false;
      if (var2) {
         var2 = var3;
      } else {
         Iterator var4 = this.iterator();

         while (true) {
            var2 = var3;
            if (!var4.hasNext()) {
               break;
            }

            if (com.nachofarm.runtime.k.TypeC.a(var4.next(), var1)) {
               var2 = true;
               break;
            }
         }
      }

      return var2;
   }

   @Override
   public final boolean containsAll(Collection var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      boolean var2 = var1.isEmpty();
      boolean var3 = true;
      if (var2) {
         var2 = var3;
      } else {
         Iterator var4 = var1.iterator();

         while (true) {
            var2 = var3;
            if (!var4.hasNext()) {
               break;
            }

            if (!this.contains(var4.next())) {
               var2 = false;
               break;
            }
         }
      }

      return var2;
   }

   @Override
   public final boolean equals(Object var1) {
      boolean var3 = true;
      if (var1 == this) {
         return true;
      }

      if (!(var1 instanceof List)) {
         return false;
      }

      List other = (List) var1;
      if (this.size() == other.size()) {
         Iterator var4 = other.iterator();
         Iterator var6 = this.iterator();

         do {
            boolean var2 = var3;
            if (!var6.hasNext()) {
               return var2;
            }
         } while (com.nachofarm.runtime.k.TypeC.a(var6.next(), var4.next()));
      }

      return false;
   }

   @Override
   public final int hashCode() {
      Iterator var3 = this.iterator();
      int var1 = 1;

      while (var3.hasNext()) {
         Object var4 = var3.next();
         int var2;
         if (var4 != null) {
            var2 = var4.hashCode();
         } else {
            var2 = 0;
         }

         var1 = var1 * 31 + var2;
      }

      return var1;
   }

   @Override
   public int indexOf(Object var1) {
      Iterator var3 = this.iterator();
      int var2 = 0;

      while (true) {
         if (!var3.hasNext()) {
            var2 = -1;
            break;
         }

         if (com.nachofarm.runtime.k.TypeC.a(var3.next(), var1)) {
            break;
         }

         var2++;
      }

      return var2;
   }

   @Override
   public final boolean isEmpty() {
      boolean var1;
      if (this.a() == 0) {
         var1 = true;
      } else {
         var1 = false;
      }

      return var1;
   }

   @Override
   public Iterator iterator() {
      return new TypeC(this);
   }

   @Override
   public int lastIndexOf(Object var1) {
      ListIterator var3 = this.listIterator(this.size());

      int var2;
      while (true) {
         if (var3.hasPrevious()) {
            if (!com.nachofarm.runtime.k.TypeC.a(var3.previous(), var1)) {
               continue;
            }

            var2 = var3.nextIndex();
            break;
         }

         var2 = -1;
         break;
      }

      return var2;
   }

   @Override
   public ListIterator listIterator() {
      return new TypeD(this, 0);
   }

   @Override
   public ListIterator listIterator(int var1) {
      return new TypeD(this, var1);
   }

   @Override
   public final Object remove(int var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean remove(Object var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean removeAll(Collection var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean retainAll(Collection var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final Object set(int var1, Object var2) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final List subList(int var1, int var2) {
      return new TypeE(this, var1, var2);
   }

   @Override
   public final Object[] toArray() {
      return com.nachofarm.runtime.k.TypeC.e(this);
   }

   @Override
   public final Object[] toArray(Object[] var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "array");
      return com.nachofarm.runtime.k.TypeC.f(this, var1);
   }

   @Override
   public final String toString() {
      return TypeJ.l(this, ", ", "[", "]", new TypeA(this), 24);
   }

   @Override
   public final int size() {
      return a();
   }
}
