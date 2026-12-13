package sample.shop.orders.application.internal;

import sample.shop.kernel.model.money.Money;

public final class Pricing {
  private Pricing() {}

  public static Money total(Money... prices) {
    Money sum = new Money(0);
    for (Money p : prices) {
      sum = sum.plus(p);
    }
    return sum;
  }
}
