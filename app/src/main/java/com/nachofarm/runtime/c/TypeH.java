package com.nachofarm.runtime.c;

import java.lang.reflect.Array;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.NoSuchElementException;

public final class TypeH extends TypeG {
   public static final Object[] d = new Object[0];
   public int a;
   public Object[] b = d;
   public int c;

   @Override
   public final int a() {
      return this.c;
   }

   @Override
   public final void add(int var1, Object var2) {
      int var3 = this.c;
      if (var1 < 0 || var1 > var3) {
         throw new IndexOutOfBoundsException("index: " + var1 + ", size: " + var3);
      }

      if (var1 == var3) {
         this.c(var2);
      } else if (var1 == 0) {
         this.j();
         this.e(this.c + 1);
         var3 = this.a;
         var1 = var3;
         if (var3 == 0) {
            Object[] var23 = this.b;
            com.nachofarm.runtime.k.TypeC.c(var23, "<this>");
            var1 = var23.length;
         }

         this.a = --var1;
         this.b[var1] = var2;
         this.c++;
      } else {
         this.j();
         this.e(this.c + 1);
         var3 = this.i(this.a + var1);
         int var4 = this.c;
         if (var1 < var4 + 1 >> 1) {
            if (var3 == 0) {
               Object[] var5 = this.b;
               com.nachofarm.runtime.k.TypeC.c(var5, "<this>");
               var1 = var5.length - 1;
            } else {
               var1 = var3 - 1;
            }

            var3 = this.a;
            if (var3 == 0) {
               Object[] var16 = this.b;
               com.nachofarm.runtime.k.TypeC.c(var16, "<this>");
               var3 = var16.length - 1;
            } else {
               var3--;
            }

            var4 = this.a;
            if (var1 >= var4) {
               Object[] var17 = this.b;
               var17[var3] = var17[var4];
               TypeI.f(var17, var17, var4, var4 + 1, var1 + 1);
            } else {
               Object[] var18 = this.b;
               TypeI.f(var18, var18, var4 - 1, var4, var18.length);
               var18 = this.b;
               var18[var18.length - 1] = var18[0];
               TypeI.f(var18, var18, 0, 1, var1 + 1);
            }

            this.b[var1] = var2;
            this.a = var3;
         } else {
            var1 = this.i(var4 + this.a);
            if (var3 < var1) {
               Object[] var20 = this.b;
               TypeI.f(var20, var20, var3 + 1, var3, var1);
            } else {
               Object[] var21 = this.b;
               TypeI.f(var21, var21, 1, 0, var1);
               var21 = this.b;
               var21[0] = var21[var21.length - 1];
               TypeI.f(var21, var21, var3 + 1, var3, var21.length - 1);
            }

            this.b[var3] = var2;
         }

         this.c++;
      }
   }

   @Override
   public final boolean add(Object var1) {
      this.c(var1);
      return true;
   }

   @Override
   public final boolean addAll(int var1, Collection var2) {
      com.nachofarm.runtime.k.TypeC.c(var2, "elements");
      int var3 = this.c;
      if (var1 < 0 || var1 > var3) {
         StringBuilder var10 = new StringBuilder("index: ");
         var10.append(var1);
         var10.append(", size: ");
         var10.append(var3);
         throw new IndexOutOfBoundsException(var10.toString());
      }

      if (var2.isEmpty()) {
         return false;
      }

      if (var1 == this.c) {
         return this.addAll(var2);
      }

      this.j();
      var3 = this.c;
      this.e(var2.size() + var3);
      var3 = this.a;
      int var5 = this.i(this.c + var3);
      var3 = this.i(this.a + var1);
      int var4 = var2.size();
      if (var1 < this.c + 1 >> 1) {
         var5 = this.a;
         var1 = var5 - var4;
         if (var3 >= var5) {
            if (var1 >= 0) {
               Object[] var7 = this.b;
               TypeI.f(var7, var7, var1, var5, var3);
            } else {
               Object[] var17 = this.b;
               var1 += var17.length;
               int var6 = var17.length - var1;
               if (var6 >= var3 - var5) {
                  TypeI.f(var17, var17, var1, var5, var3);
               } else {
                  TypeI.f(var17, var17, var1, var5, var5 + var6);
                  var17 = this.b;
                  TypeI.f(var17, var17, 0, this.a + var6, var3);
               }
            }
         } else {
            Object[] var19 = this.b;
            TypeI.f(var19, var19, var1, var5, var19.length);
            if (var4 >= var3) {
               var19 = this.b;
               TypeI.f(var19, var19, var19.length - var4, 0, var3);
            } else {
               var19 = this.b;
               TypeI.f(var19, var19, var19.length - var4, 0, var4);
               var19 = this.b;
               TypeI.f(var19, var19, 0, var4, var3);
            }
         }

         this.a = var1;
         this.d(this.g(var3 - var4), var2);
      } else {
         var1 = var3 + var4;
         if (var3 < var5) {
            var4 += var5;
            Object[] var23 = this.b;
            if (var4 <= var23.length) {
               TypeI.f(var23, var23, var1, var3, var5);
            } else if (var1 >= var23.length) {
               TypeI.f(var23, var23, var1 - var23.length, var3, var5);
            } else {
               var4 = var5 - (var4 - var23.length);
               TypeI.f(var23, var23, 0, var4, var5);
               var23 = this.b;
               TypeI.f(var23, var23, var1, var3, var4);
            }
         } else {
            Object[] var25 = this.b;
            TypeI.f(var25, var25, var4, 0, var5);
            var25 = this.b;
            if (var1 >= var25.length) {
               TypeI.f(var25, var25, var1 - var25.length, var3, var25.length);
            } else {
               TypeI.f(var25, var25, 0, var25.length - var4, var25.length);
               var25 = this.b;
               TypeI.f(var25, var25, var1, var3, var25.length - var4);
            }
         }

         this.d(var3, var2);
      }

      return true;
   }

   @Override
   public final boolean addAll(Collection var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      if (var1.isEmpty()) {
         return false;
      }

      this.j();
      int var2 = this.a();
      this.e(var1.size() + var2);
      var2 = this.a;
      this.d(this.i(this.a() + var2), var1);
      return true;
   }

   @Override
   public final Object b(int var1) {
      int var2 = this.c;
      if (var1 < 0 || var1 >= var2) {
         StringBuilder var14 = new StringBuilder("index: ");
         var14.append(var1);
         var14.append(", size: ");
         var14.append(var2);
         throw new IndexOutOfBoundsException(var14.toString());
      }

      if (var1 == TypeK.f(this)) {
         if (!this.isEmpty()) {
            this.j();
            var1 = this.a;
            var1 = this.i(TypeK.f(this) + var1);
            Object[] var13 = this.b;
            Object var20 = var13[var1];
            var13[var1] = null;
            this.c--;
            return var20;
         } else {
            throw new NoSuchElementException("ArrayDeque is empty.");
         }
      } else {
         if (var1 == 0) {
            return this.k();
         }

         this.j();
         var2 = this.i(this.a + var1);
         Object[] var4 = this.b;
         Object var3 = var4[var2];
         if (var1 < this.c >> 1) {
            var1 = this.a;
            if (var2 >= var1) {
               TypeI.f(var4, var4, var1 + 1, var1, var2);
            } else {
               TypeI.f(var4, var4, 1, 0, var2);
               var4 = this.b;
               var4[0] = var4[var4.length - 1];
               var1 = this.a;
               TypeI.f(var4, var4, var1 + 1, var1, var4.length - 1);
            }

            var4 = this.b;
            var1 = this.a;
            var4[var1] = null;
            this.a = this.f(var1);
         } else {
            var1 = this.a;
            var1 = this.i(TypeK.f(this) + var1);
            if (var2 <= var1) {
               var4 = this.b;
               TypeI.f(var4, var4, var2, var2 + 1, var1 + 1);
            } else {
               var4 = this.b;
               TypeI.f(var4, var4, var2, var2 + 1, var4.length);
               var4 = this.b;
               var4[var4.length - 1] = var4[0];
               TypeI.f(var4, var4, 0, 1, var1 + 1);
            }

            this.b[var1] = null;
         }

         this.c--;
         return var3;
      }
   }

   public final void c(Object var1) {
      this.j();
      this.e(this.a() + 1);
      Object[] var3 = this.b;
      int var2 = this.a;
      var3[this.i(this.a() + var2)] = var1;
      this.c = this.a() + 1;
   }

   @Override
   public final void clear() {
      if (!this.isEmpty()) {
         this.j();
         int var1 = this.a;
         var1 = this.i(this.a() + var1);
         this.h(this.a, var1);
      }

      this.a = 0;
      this.c = 0;
   }

   @Override
   public final boolean contains(Object var1) {
      boolean var2;
      if (this.indexOf(var1) != -1) {
         var2 = true;
      } else {
         var2 = false;
      }

      return var2;
   }

   public final void d(int var1, Collection var2) {
      Iterator var4 = var2.iterator();
      int var3 = this.b.length;

      while (var1 < var3 && var4.hasNext()) {
         this.b[var1] = var4.next();
         var1++;
      }

      var3 = this.a;

      for (int var5 = 0; var5 < var3 && var4.hasNext(); var5++) {
         this.b[var5] = var4.next();
      }

      var1 = this.a();
      this.c = var2.size() + var1;
   }

   public final void e(int var1) {
      if (var1 >= 0) {
         Object[] var5 = this.b;
         if (var1 > var5.length) {
            if (var5 == d) {
               int var9 = var1;
               if (var1 < 10) {
                  var9 = 10;
               }

               this.b = new Object[var9];
            } else {
               int var2 = var5.length;
               int var3 = var2 + (var2 >> 1);
               var2 = var3;
               if (var3 - var1 < 0) {
                  var2 = var1;
               }

               var3 = var2;
               if (var2 - 2147483639 > 0) {
                  if (var1 > 2147483639) {
                     var3 = Integer.MAX_VALUE;
                  } else {
                     var3 = 2147483639;
                  }
               }

               Object[] var4 = new Object[var3];
               TypeI.f(var5, var4, 0, this.a, var5.length);
               var5 = this.b;
               var2 = var5.length;
               var1 = this.a;
               TypeI.f(var5, var4, var2 - var1, 0, var1);
               this.a = 0;
               this.b = var4;
            }
         }
      } else {
         throw new IllegalStateException("Deque is too big.");
      }
   }

   public final int f(int var1) {
      Object[] var2 = this.b;
      com.nachofarm.runtime.k.TypeC.c(var2, "<this>");
      if (var1 == var2.length - 1) {
         var1 = 0;
      } else {
         var1++;
      }

      return var1;
   }

   public final int g(int var1) {
      int var2 = var1;
      if (var1 < 0) {
         var2 = var1 + this.b.length;
      }

      return var2;
   }

   @Override
   public final Object get(int var1) {
      int var2 = this.a();
      if (var1 >= 0 && var1 < var2) {
         return this.b[this.i(this.a + var1)];
      }

      StringBuilder var3 = new StringBuilder("index: ");
      var3.append(var1);
      var3.append(", size: ");
      var3.append(var2);
      throw new IndexOutOfBoundsException(var3.toString());
   }

   public final void h(int var1, int var2) {
      if (var1 < var2) {
         Object[] var3 = this.b;
         com.nachofarm.runtime.k.TypeC.c(var3, "<this>");
         Arrays.fill(var3, var1, var2, null);
      } else {
         Object[] var4 = this.b;
         Arrays.fill(var4, var1, var4.length, null);
         var4 = this.b;
         com.nachofarm.runtime.k.TypeC.c(var4, "<this>");
         Arrays.fill(var4, 0, var2, null);
      }
   }

   public final int i(int var1) {
      Object[] var3 = this.b;
      int var2 = var1;
      if (var1 >= var3.length) {
         var2 = var1 - var3.length;
      }

      return var2;
   }

   @Override
   public final int indexOf(Object var1) {
      int var2 = this.a;
      int var3 = this.i(this.a() + var2);
      var2 = this.a;
      if (var2 < var3) {
         while (var2 < var3) {
            if (com.nachofarm.runtime.k.TypeC.a(var1, this.b[var2])) {
               var3 = this.a;
               return var2 - var3;
            }

            var2++;
         }
      } else if (var2 >= var3) {
         for (int var4 = this.b.length; var2 < var4; var2++) {
            if (com.nachofarm.runtime.k.TypeC.a(var1, this.b[var2])) {
               var3 = this.a;
               return var2 - var3;
            }
         }

         for (var2 = 0; var2 < var3; var2++) {
            if (com.nachofarm.runtime.k.TypeC.a(var1, this.b[var2])) {
               var2 += this.b.length;
               var3 = this.a;
               return var2 - var3;
            }
         }
      }

      return -1;
   }

   @Override
   public final boolean isEmpty() {
      boolean var1;
      if (this.a() == 0) {
         var1 = true;
      } else {
         var1 = false;
      }

      return var1;
   }

   public final void j() {
      super.modCount++;
   }

   public final Object k() {
      if (!this.isEmpty()) {
         this.j();
         Object[] var2 = this.b;
         int var1 = this.a;
         Object var3 = var2[var1];
         var2[var1] = null;
         this.a = this.f(var1);
         this.c = this.a() - 1;
         return var3;
      } else {
         throw new NoSuchElementException("ArrayDeque is empty.");
      }
   }

   @Override
   public final int lastIndexOf(Object var1) {
      int var2 = this.a;
      var2 = this.i(this.c + var2);
      int var3 = this.a;
      if (var3 < var2) {
         if (var3 <= --var2) {
            while (true) {
               if (com.nachofarm.runtime.k.TypeC.a(var1, this.b[var2])) {
                  var3 = this.a;
                  return var2 - var3;
               }

               if (var2 == var3) {
                  break;
               }

               var2--;
            }
         }
      } else if (var3 > var2) {
         var2--;

         while (-1 < var2) {
            if (com.nachofarm.runtime.k.TypeC.a(var1, this.b[var2])) {
               var2 += this.b.length;
               var3 = this.a;
               return var2 - var3;
            }

            var2--;
         }

         Object[] var4 = this.b;
         com.nachofarm.runtime.k.TypeC.c(var4, "<this>");
         var2 = var4.length - 1;
         var3 = this.a;
         if (var3 <= var2) {
            while (!com.nachofarm.runtime.k.TypeC.a(var1, this.b[var2])) {
               if (var2 == var3) {
                  return -1;
               }

               var2--;
            }

            var3 = this.a;
            return var2 - var3;
         }
      }

      return -1;
   }

   @Override
   public final boolean remove(Object var1) {
      int var2 = this.indexOf(var1);
      if (var2 == -1) {
         return false;
      }

      this.b(var2);
      return true;
   }

   @Override
   public final boolean removeAll(Collection var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      boolean var10 = this.isEmpty();
      byte var4 = 0;
      boolean var9 = false;
      boolean var7 = false;
      boolean var8 = var9;
      if (!var10) {
         if (this.b.length == 0) {
            var8 = var9;
         } else {
            int var2 = this.a;
            int var5 = this.i(this.c + var2);
            var2 = this.a;
            if (var2 < var5) {
               int var17 = var2;

               while (var2 < var5) {
                  Object var19 = this.b[var2];
                  if (!var1.contains(var19)) {
                     this.b[var17] = var19;
                     var17++;
                  } else {
                     var7 = true;
                  }

                  var2++;
               }

               Object[] var13 = this.b;
               com.nachofarm.runtime.k.TypeC.c(var13, "<this>");
               Arrays.fill(var13, var17, var5, null);
               var2 = var17;
            } else {
               int var6 = this.b.length;
               var7 = false;
               int var3 = var2;

               while (var2 < var6) {
                  Object[] var11 = this.b;
                  Object var12 = var11[var2];
                  var11[var2] = null;
                  if (!var1.contains(var12)) {
                     this.b[var3] = var12;
                     var3++;
                  } else {
                     var7 = true;
                  }

                  var2++;
               }

               var2 = this.i(var3);

               for (int var16 = var4; var16 < var5; var16++) {
                  Object[] var18 = this.b;
                  Object var20 = var18[var16];
                  var18[var16] = null;
                  if (!var1.contains(var20)) {
                     this.b[var2] = var20;
                     var2 = this.f(var2);
                  } else {
                     var7 = true;
                  }
               }
            }

            var8 = var7;
            if (var7) {
               this.j();
               this.c = this.g(var2 - this.a);
               var8 = var7;
            }
         }
      }

      return var8;
   }

   @Override
   public final void removeRange(int var1, int var2) {
      TypeB.a(var1, var2, this.c);
      int var6 = var2 - var1;
      if (var6 != 0) {
         if (var6 == this.c) {
            this.clear();
         } else if (var6 == 1) {
            this.b(var1);
         } else {
            this.j();
            if (var1 < this.c - var2) {
               int var4 = this.i(var1 - 1 + this.a);
               int var3 = this.i(var2 - 1 + this.a);
               var2 = var4;

               while (var1 > 0) {
                  int var5 = var2 + 1;
                  var4 = Math.min(var1, Math.min(var5, var3 + 1));
                  Object[] var7 = this.b;
                  var3 -= var4;
                  var2 -= var4;
                  TypeI.f(var7, var7, var3 + 1, var2 + 1, var5);
                  var2 = this.g(var2);
                  var3 = this.g(var3);
                  var1 -= var4;
               }

               var1 = this.i(this.a + var6);
               this.h(this.a, var1);
               this.a = var1;
            } else {
               int var19 = this.i(this.a + var2);
               var1 = this.i(this.a + var1);
               int var18 = this.c;
               int var16 = var2;
               var2 = var19;

               while (true) {
                  var18 -= var16;
                  if (var18 <= 0) {
                     var1 = this.a;
                     var1 = this.i(this.c + var1);
                     this.h(this.g(var1 - var6), var1);
                     break;
                  }

                  Object[] var21 = this.b;
                  var16 = Math.min(var18, Math.min(var21.length - var2, var21.length - var1));
                  var21 = this.b;
                  var19 = var2 + var16;
                  TypeI.f(var21, var21, var1, var2, var19);
                  var2 = this.i(var19);
                  var1 = this.i(var1 + var16);
               }
            }

            this.c -= var6;
         }
      }
   }

   @Override
   public final boolean retainAll(Collection var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "elements");
      boolean var10 = this.isEmpty();
      byte var4 = 0;
      boolean var7 = false;
      boolean var9 = false;
      boolean var8 = var7;
      if (!var10) {
         if (this.b.length == 0) {
            var8 = var7;
         } else {
            int var2 = this.a;
            int var5 = this.i(this.c + var2);
            var2 = this.a;
            if (var2 < var5) {
               int var17 = var2;
               var7 = var9;

               while (var2 < var5) {
                  Object var20 = this.b[var2];
                  if (var1.contains(var20)) {
                     this.b[var17] = var20;
                     var17++;
                  } else {
                     var7 = true;
                  }

                  var2++;
               }

               Object[] var13 = this.b;
               com.nachofarm.runtime.k.TypeC.c(var13, "<this>");
               Arrays.fill(var13, var17, var5, null);
               var2 = var17;
            } else {
               int var6 = this.b.length;
               var7 = false;
               int var3 = var2;

               while (var2 < var6) {
                  Object[] var11 = this.b;
                  Object var12 = var11[var2];
                  var11[var2] = null;
                  if (var1.contains(var12)) {
                     this.b[var3] = var12;
                     var3++;
                  } else {
                     var7 = true;
                  }

                  var2++;
               }

               var2 = this.i(var3);

               for (int var16 = var4; var16 < var5; var16++) {
                  Object[] var21 = this.b;
                  Object var19 = var21[var16];
                  var21[var16] = null;
                  if (var1.contains(var19)) {
                     this.b[var2] = var19;
                     var2 = this.f(var2);
                  } else {
                     var7 = true;
                  }
               }
            }

            var8 = var7;
            if (var7) {
               this.j();
               this.c = this.g(var2 - this.a);
               var8 = var7;
            }
         }
      }

      return var8;
   }

   @Override
   public final Object set(int var1, Object var2) {
      int var3 = this.a();
      if (var1 >= 0 && var1 < var3) {
         var1 = this.i(this.a + var1);
         Object[] var5 = this.b;
         Object var4 = var5[var1];
         var5[var1] = var2;
         return var4;
      } else {
         throw new IndexOutOfBoundsException("index: " + var1 + ", size: " + var3);
      }
   }

   @Override
   public final Object[] toArray() {
      return this.toArray(new Object[this.a()]);
   }

   @Override
   public final Object[] toArray(Object[] var1) {
      com.nachofarm.runtime.k.TypeC.c(var1, "array");
      int var3 = var1.length;
      int var2 = this.c;
      if (var3 < var2) {
         var1 = (Object[])Array.newInstance(var1.getClass().getComponentType(), var2);
         if (var1 == null) {
            NullPointerException var6 = new NullPointerException(
               "null cannot be cast to non-null type kotlin.Array<T of kotlin.collections.ArraysKt__ArraysJVMKt.arrayOfNulls>"
            );
            com.nachofarm.runtime.k.TypeC.d(var6);
            throw var6;
         }

         var1 = var1;
      }

      var2 = this.a;
      var3 = this.i(this.c + var2);
      var2 = this.a;
      if (var2 < var3) {
         TypeI.f(this.b, var1, 0, var2, var3);
      } else if (!this.isEmpty()) {
         Object[] var4 = this.b;
         TypeI.f(var4, var1, 0, this.a, var4.length);
         var4 = this.b;
         TypeI.f(var4, var1, var4.length - this.a, 0, var3);
      }

      var2 = this.c;
      if (var2 < var1.length) {
         var1[var2] = null;
      }

      return var1;
   }
}
