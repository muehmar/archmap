package sample.shop.orders.infrastructure.log;

import sample.shop.kernel.model.ids.OrderId;

public final class OrderLog {
  private OrderLog() {}

  public static void created(OrderId id) {
    System.out.println("created " + id);
  }
}
