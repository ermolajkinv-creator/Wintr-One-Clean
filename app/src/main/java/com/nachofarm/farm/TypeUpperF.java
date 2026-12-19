package com.nachofarm.farm;

public final class TypeUpperF {
   public final String a;
   public final int b;
   public final int c;

   public TypeUpperF(String var1, int var2, int var3) {
      this.a = var1;
      this.b = var2;
      this.c = var3;
   }

   @Override
   public final boolean equals(Object var1) {
      if (this == var1) {
         return true;
      } else if (!(var1 instanceof TypeUpperF)) {
         return false;
      } else {
         TypeUpperF var2 = (TypeUpperF)var1;
         String var3 = var2.a;
         if (!this.a.equals(var3)) {
            return false;
         } else {
            return this.b != var2.b ? false : this.c == var2.c;
         }
      }
   }

   @Override
   public final int hashCode() {
      return (this.a.hashCode() * 31 + this.b) * 31 + this.c;
   }

   @Override
   public final String toString() {
      StringBuilder var1 = new StringBuilder("Order(name=");
      var1.append(this.a);
      var1.append(", quantity=");
      var1.append(this.b);
      var1.append(", reward=");
      var1.append(this.c);
      var1.append(')');
      return var1.toString();
   }
}
