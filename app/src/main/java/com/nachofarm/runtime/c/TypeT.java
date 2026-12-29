package com.nachofarm.runtime.c;

import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.Set;

public final class TypeT implements Set, Serializable {
   public static final TypeT a = new TypeT();

   @Override
   public final boolean addAll(Collection var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final void clear() {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean contains(Object var1) {
      if (!(var1 instanceof Void)) {
         return false;
      }

      com.nachofarm.runtime.k.TypeC.c((Void)var1, "element");
      return false;
   }

   @Override
   public final boolean containsAll(Collection var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      return var1.isEmpty();
   }

   @Override
   public final boolean equals(Object var1) {
      boolean var2;
      if (var1 instanceof Set && ((Set)var1).isEmpty()) {
         var2 = true;
      } else {
         var2 = false;
      }

      return var2;
   }

   @Override
   public final int hashCode() {
      return 0;
   }

   @Override
   public final boolean isEmpty() {
      return true;
   }

   @Override
   public final Iterator iterator() {
      return TypeQ.a;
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
      return "[]";
   }

   @Override
   public final int size() {
      return 0;
   }

   @Override
   public final boolean add(Object element) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
