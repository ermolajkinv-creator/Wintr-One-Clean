package com.nachofarm.runtime.p;

import com.nachofarm.runtime.q.TypeB;
import java.util.Iterator;

public final class TypeA implements Iterable {
   public final TypeB a;

   public TypeA(TypeB var1) {
      this.a = var1;
   }

   @Override
   public final Iterator iterator() {
      return new com.nachofarm.runtime.q.TypeA(this.a);
   }
}
