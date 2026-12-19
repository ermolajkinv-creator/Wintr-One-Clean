package com.nachofarm.runtime.q;

import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

public final class TypeA implements Iterator {
   public int a;
   public int b;
   public int c;
   public com.nachofarm.runtime.n.TypeC d;
   public int e;
   public final TypeB f;

   public TypeA(TypeB var1) {
      this.f = var1;
      this.a = -1;
      int var2 = var1.a.length();
      var2 = com.nachofarm.runtime.c.TypeB.b(var1.b, 0, var2);
      this.b = var2;
      this.c = var2;
   }

   public final void a() {
      int var1 = this.c;
      com.nachofarm.runtime.b.TypeB var8 = null;
      byte var3 = 0;
      if (var1 < 0) {
         this.a = 0;
         this.d = null;
      } else {
         label93: {
            String var9;
            label92: {
               TypeB var7 = this.f;
               var9 = var7.a;
               int var2 = var7.c;
               if (var2 > 0) {
                  int var4 = this.e + 1;
                  this.e = var4;
                  if (var4 >= var2) {
                     break label92;
                  }
               }

               if (var1 <= var9.length()) {
                  com.nachofarm.runtime.b.TypeB var28;
                  label107: {
                     TypeI var25 = var7.d;
                     var2 = this.c;
                     List var10 = var25.a;
                     boolean var6 = var25.b;
                     if (!var6 && var10.size() == 1) {
                        var1 = var10.size();
                        if (var1 == 0) {
                           throw new NoSuchElementException("List is empty.");
                        }

                        if (var1 != 1) {
                           throw new IllegalArgumentException("List has more than one element.");
                        }

                        String var29 = (String)var10.get(0);
                        var1 = TypeJ.g(var2, 4, var9, var29);
                        if (var1 >= 0) {
                           var28 = new com.nachofarm.runtime.b.TypeB(var1, var29);
                           break label107;
                        }
                     } else {
                        var1 = var2;
                        if (var2 < 0) {
                           var1 = 0;
                        }

                        int var23 = (new com.nachofarm.runtime.n.TypeC(var1, var9.length(), 1)).b;
                        var2 = var1;
                        if (var1 <= var23) {
                           while (true) {
                              Iterator var11 = var10.iterator();

                              Object var26;
                              label75: {
                                 while (var11.hasNext()) {
                                    var26 = var11.next();
                                    String var12 = (String)var26;
                                    var1 = var12.length();
                                    boolean var5;
                                    if (!var6) {
                                       var5 = var12.regionMatches(0, var9, var2, var1);
                                    } else {
                                       var5 = var12.regionMatches(var6, 0, var9, var2, var1);
                                    }

                                    if (var5) {
                                       break label75;
                                    }
                                 }

                                 var26 = null;
                              }

                              String var27 = (String)var26;
                              if (var27 != null) {
                                 var28 = new com.nachofarm.runtime.b.TypeB(var2, var27);
                                 break label107;
                              }

                              if (var2 == var23) {
                                 break;
                              }

                              var2++;
                           }
                        }
                     }

                     var28 = null;
                  }

                  if (var28 != null) {
                     var1 = ((String)var28.b).length();
                     var8 = new com.nachofarm.runtime.b.TypeB(var28.a, var1);
                  }

                  if (var8 == null) {
                     this.d = new com.nachofarm.runtime.n.TypeC(this.b, var9.length() - 1, 1);
                     this.c = -1;
                  } else {
                     var1 = ((Number)var8.a).intValue();
                     var2 = ((Number)var8.b).intValue();
                     this.d = com.nachofarm.runtime.c.TypeB.e(this.b, var1);
                     int var24 = var1 + var2;
                     this.b = var24;
                     byte var19 = var3;
                     if (var2 == 0) {
                        var19 = 1;
                     }

                     this.c = var24 + var19;
                  }
                  break label93;
               }
            }

            this.d = new com.nachofarm.runtime.n.TypeC(this.b, var9.length() - 1, 1);
            this.c = -1;
         }

         this.a = 1;
      }
   }

   @Override
   public final boolean hasNext() {
      if (this.a == -1) {
         this.a();
      }

      int var1 = this.a;
      boolean var2 = true;
      if (var1 != 1) {
         var2 = false;
      }

      return var2;
   }

   @Override
   public final Object next() {
      if (this.a == -1) {
         this.a();
      }

      if (this.a != 0) {
         com.nachofarm.runtime.n.TypeC var1 = this.d;
         if (var1 != null) {
            this.d = null;
            this.a = -1;
            return var1;
         } else {
            NullPointerException var2 = new NullPointerException("null cannot be cast to non-null type kotlin.ranges.IntRange");
            com.nachofarm.runtime.k.TypeC.d(var2);
            throw var2;
         }
      } else {
         throw new NoSuchElementException();
      }
   }

   @Override
   public final void remove() {
      throw new UnsupportedOperationException("Operation is not supported for read-only collection");
   }
}
