package com.nachofarm.runtime.k;

import com.nachofarm.game.FarmActivity;
import com.nachofarm.runtime.c.TypeK;
import com.nachofarm.runtime.j.TypeJ;
import com.nachofarm.runtime.j.TypeL;
import com.nachofarm.runtime.j.TypeM;
import com.nachofarm.runtime.j.TypeN;
import com.nachofarm.runtime.j.TypeO;
import com.nachofarm.runtime.j.TypeP;
import com.nachofarm.runtime.j.TypeQ;
import com.nachofarm.runtime.j.TypeR;
import com.nachofarm.runtime.j.TypeS;
import com.nachofarm.runtime.j.TypeT;
import com.nachofarm.runtime.j.TypeU;
import com.nachofarm.runtime.j.TypeV;
import com.nachofarm.runtime.q.TypeI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class TypeB implements com.nachofarm.runtime.o.TypeA, TypeA {
   public static final Map<Class, Integer> a;

   static {
      List var1 = TypeK.g(
         com.nachofarm.runtime.j.TypeA.class,
         TypeL.class,
         TypeI.class,
         TypeP.class,
         TypeQ.class,
         TypeR.class,
         TypeS.class,
         TypeT.class,
         TypeU.class,
         TypeV.class,
         com.nachofarm.runtime.j.TypeB.class,
         com.nachofarm.runtime.j.TypeC.class,
         com.nachofarm.runtime.j.TypeD.class,
         com.nachofarm.runtime.j.TypeE.class,
         com.nachofarm.runtime.j.TypeF.class,
         com.nachofarm.runtime.j.TypeG.class,
         com.nachofarm.runtime.j.TypeH.class,
         com.nachofarm.runtime.j.TypeI.class,
         TypeJ.class,
         com.nachofarm.runtime.j.TypeK.class,
         TypeM.class,
         TypeN.class,
         TypeO.class
      );
      ArrayList var3 = new ArrayList(com.nachofarm.runtime.c.TypeL.h(var1));
      Iterator var7 = var1.iterator();

      for (int var0 = 0; var7.hasNext(); var0++) {
         Object var2 = var7.next();
         if (var0 < 0) {
            throw new ArithmeticException("Index overflow has happened.");
         }

         var3.add(new com.nachofarm.runtime.b.TypeB((Class)var2, var0));
      }

      Map var8 = com.nachofarm.runtime.c.TypeS.a;
      int var5 = var3.size();
      if (var5 != 0) {
         if (var5 != 1) {
            LinkedHashMap var14 = new LinkedHashMap(com.nachofarm.runtime.c.TypeB.d(var3.size()));
            Iterator var20 = var3.iterator();

            while (true) {
               var8 = var14;
               if (!var20.hasNext()) {
                  break;
               }

               com.nachofarm.runtime.b.TypeB var9 = (com.nachofarm.runtime.b.TypeB)var20.next();
               var14.put(var9.a, var9.b);
            }
         } else {
            com.nachofarm.runtime.b.TypeB var10 = (com.nachofarm.runtime.b.TypeB)var3.get(0);
            TypeC.c(var10, "pair");
            var8 = Collections.singletonMap(var10.a, var10.b);
            TypeC.b(var8, "singletonMap(...)");
         }
      }

      a = var8;
      HashMap<String, String> var15 = new HashMap<>();
      var15.put("boolean", "kotlin.Boolean");
      var15.put("char", "kotlin.Char");
      var15.put("byte", "kotlin.Byte");
      var15.put("short", "kotlin.Short");
      var15.put("int", "kotlin.Int");
      var15.put("float", "kotlin.Float");
      var15.put("long", "kotlin.Long");
      var15.put("double", "kotlin.Double");
      HashMap var21 = new HashMap();
      var21.put("java.lang.Boolean", "kotlin.Boolean");
      var21.put("java.lang.Character", "kotlin.Char");
      var21.put("java.lang.Byte", "kotlin.Byte");
      var21.put("java.lang.Short", "kotlin.Short");
      var21.put("java.lang.Integer", "kotlin.Int");
      var21.put("java.lang.Float", "kotlin.Float");
      var21.put("java.lang.Long", "kotlin.Long");
      var21.put("java.lang.Double", "kotlin.Double");
      HashMap<String, String> var11 = new HashMap<>();
      var11.put("java.lang.Object", "kotlin.Any");
      var11.put("java.lang.String", "kotlin.String");
      var11.put("java.lang.CharSequence", "kotlin.CharSequence");
      var11.put("java.lang.Throwable", "kotlin.Throwable");
      var11.put("java.lang.Cloneable", "kotlin.Cloneable");
      var11.put("java.lang.Number", "kotlin.Number");
      var11.put("java.lang.Comparable", "kotlin.Comparable");
      var11.put("java.lang.Enum", "kotlin.Enum");
      var11.put("java.lang.annotation.Annotation", "kotlin.Annotation");
      var11.put("java.lang.Iterable", "kotlin.collections.Iterable");
      var11.put("java.util.Iterator", "kotlin.collections.Iterator");
      var11.put("java.util.Collection", "kotlin.collections.Collection");
      var11.put("java.util.List", "kotlin.collections.List");
      var11.put("java.util.Set", "kotlin.collections.Set");
      var11.put("java.util.ListIterator", "kotlin.collections.ListIterator");
      var11.put("java.util.Map", "kotlin.collections.Map");
      var11.put("java.util.Map$Entry", "kotlin.collections.Map.Entry");
      var11.put("kotlin.jvm.internal.StringCompanionObject", "kotlin.String.Companion");
      var11.put("kotlin.jvm.internal.EnumCompanionObject", "kotlin.Enum.Companion");
      var11.putAll(var15);
      var11.putAll(var21);
      Collection<String> var16 = var15.values();
      TypeC.b(var16, "<get-values>(...)");

      for (String var4 : var16) {
         StringBuilder var17 = new StringBuilder("kotlin.jvm.internal.");
         if (var4 == null) {
            NullPointerException var12 = new NullPointerException();
            TypeC.d(var12);
            throw var12;
         }

         var17.append(com.nachofarm.runtime.q.TypeJ.i(var4));
         var17.append("CompanionObject");
         var11.put(var17.toString(), var4.concat(".Companion"));
      }

      for (Entry var23 : a.entrySet()) {
         Class var26 = (Class)var23.getKey();
         var5 = ((Number)var23.getValue()).intValue();
         String var24 = var26.getName();
         StringBuilder var27 = new StringBuilder("kotlin.Function");
         var27.append(var5);
         var11.put(var24, var27.toString());
      }

      var15 = new LinkedHashMap(com.nachofarm.runtime.c.TypeB.d(var11.size()));

      for (Entry<String, String> var25 : var11.entrySet()) {
         var15.put(var25.getKey(), com.nachofarm.runtime.q.TypeJ.i((String)var25.getValue()));
      }
   }

   @Override
   public final Class a() {
      return FarmActivity.class;
   }

   @Override
   public final boolean equals(Object var1) {
      boolean var2;
      if (var1 instanceof TypeB && com.nachofarm.runtime.c.TypeB.c(this).equals(com.nachofarm.runtime.c.TypeB.c((com.nachofarm.runtime.o.TypeA)var1))) {
         var2 = true;
      } else {
         var2 = false;
      }

      return var2;
   }

   @Override
   public final int hashCode() {
      return com.nachofarm.runtime.c.TypeB.c(this).hashCode();
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder();
      var1.append(FarmActivity.class.toString());
      var1.append(" (Kotlin reflection is not available)");
      return var1.toString();
   }
}
