package com.nachofarm.runtime.c;

import java.util.AbstractList;
import java.util.List;

public abstract class TypeG extends AbstractList implements List {
   public abstract int a();

   public abstract Object b(int var1);

   @Override
   public final int size() {
      return a();
   }

   @Override
   public final Object remove(int index) {
      return b(index);
   }
}
