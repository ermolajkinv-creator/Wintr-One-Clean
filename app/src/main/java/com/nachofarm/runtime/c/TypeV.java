package com.nachofarm.runtime.c;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.ListIterator;

public final class TypeV extends TypeG {
   public final ArrayList a;

   public TypeV(ArrayList var1) {
      this.a = var1;
   }

   @Override
   public final int a() {
      return this.a.size();
   }

   @Override
   public final void add(int var1, Object var2) {
      this.a.add(TypeJ.k(this, var1), var2);
   }

   @Override
   public final Object b(int var1) {
      return this.a.remove(TypeJ.j(this, var1));
   }

   @Override
   public final void clear() {
      this.a.clear();
   }

   @Override
   public final Object get(int var1) {
      return this.a.get(TypeJ.j(this, var1));
   }

   @Override
   public final Iterator iterator() {
      return new TypeU(this, 0);
   }

   @Override
   public final ListIterator listIterator() {
      return new TypeU(this, 0);
   }

   @Override
   public final ListIterator listIterator(int var1) {
      return new TypeU(this, var1);
   }

   @Override
   public final Object set(int var1, Object var2) {
      return this.a.set(TypeJ.j(this, var1), var2);
   }
}
