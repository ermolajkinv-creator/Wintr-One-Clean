package com.nachofarm.runtime.l;

import java.util.Random;

public final class TypeB extends ThreadLocal {
   @Override
   public final Object initialValue() {
      return new Random();
   }
}
