package com.nachofarm.runtime.c;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.ListIterator;

public final class TypeW extends TypeF {
   public final ArrayList a;

   public TypeW(ArrayList var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "delegate");
      this.a = var1;
   }

   @Override
   public final int a() {
      return this.a.size();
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
}
