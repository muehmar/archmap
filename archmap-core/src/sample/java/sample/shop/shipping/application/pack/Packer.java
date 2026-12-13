package sample.shop.shipping.application.pack;

import sample.shop.kernel.model.money.Money;
import sample.shop.orders.application.internal.Pricing;
import sample.shop.orders.model.order.Order;

public class Packer {
  public Money insuredValue(Order order) {
    return Pricing.total(order.total());
  }
}
