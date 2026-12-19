package com.nachofarm.runtime.c;

import java.io.Serializable;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.RandomAccess;

public final class TypeR implements List, Serializable, RandomAccess {
   public static final TypeR a = new TypeR();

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
      if (var1 instanceof List && ((List)var1).isEmpty()) {
         var2 = true;
      } else {
         var2 = false;
      }

      return var2;
   }

   @Override
   public final Object get(int var1) {
      StringBuilder var2 = new StringBuilder("Empty list doesn't contain element at index ");
      var2.append(var1);
      var2.append('.');
      throw new IndexOutOfBoundsException(var2.toString());
   }

   @Override
   public final int hashCode() {
      return 1;
   }

   @Override
   public final int indexOf(Object var1) {
      if (!(var1 instanceof Void)) {
         return -1;
      }

      com.nachofarm.runtime.k.TypeC.c((Void)var1, "element");
      return -1;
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
   public final int lastIndexOf(Object var1) {
      if (!(var1 instanceof Void)) {
         return -1;
      }

      com.nachofarm.runtime.k.TypeC.c((Void)var1, "element");
      return -1;
   }

   @Override
   public final ListIterator listIterator() {
      return TypeQ.a;
   }

   @Override
   public final ListIterator listIterator(int var1) {
      if (var1 == 0) {
         return TypeQ.a;
      }

      StringBuilder var2 = new StringBuilder("Index: ");
      var2.append(var1);
      throw new IndexOutOfBoundsException(var2.toString());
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
   public final List subList(int var1, int var2) {
      if (var1 == 0 && var2 == 0) {
         return this;
      }

      StringBuilder var3 = new StringBuilder("fromIndex: ");
      var3.append(var1);
      var3.append(", toIndex: ");
      var3.append(var2);
      throw new IndexOutOfBoundsException(var3.toString());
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
   public final Object remove(int index) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final Object set(int index, Object value) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final void add(int index, Object value) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean add(Object value) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
