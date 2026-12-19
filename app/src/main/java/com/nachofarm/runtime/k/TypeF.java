package com.nachofarm.runtime.k;

import java.io.Serializable;

public final class TypeF implements Serializable {
   public float a;

   @Override
   public final String toString() {
      return String.valueOf(this.a);
   }
}
