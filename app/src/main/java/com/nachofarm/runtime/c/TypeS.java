package com.nachofarm.runtime.c;

import java.io.Serializable;
import java.util.Map;

public final class TypeS implements Map, Serializable {
   public static final TypeS a = new TypeS();

   @Override
   public final void clear() {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final boolean containsKey(Object var1) {
      return false;
   }

   @Override
   public final boolean containsValue(Object var1) {
      if (!(var1 instanceof Void)) {
         return false;
      }

      com.nachofarm.runtime.k.TypeC.c((Void)var1, "value");
      return false;
   }

   @Override
   public final boolean equals(Object var1) {
      boolean var2;
      if (var1 instanceof Map && ((Map)var1).isEmpty()) {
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
   public final void putAll(Map var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final Object remove(Object var1) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }

   @Override
   public final String toString() {
      return "{}";
   }

   @Override
   public final int size() {
      return 0;
   }

   @Override
   public final java.util.Set entrySet() {
      return TypeT.a;
   }

   @Override
   public final java.util.Set keySet() {
      return TypeT.a;
   }

   @Override
   public final java.util.Collection values() {
      return TypeR.a;
   }

   @Override
   public final Object get(Object key) {
      return null;
   }

   @Override
   public final Object put(Object key,Object value) {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
