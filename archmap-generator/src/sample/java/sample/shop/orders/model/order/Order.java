package sample.shop.orders.model.order;

import java.util.List;
import sample.shop.kernel.model.ids.OrderId;
import sample.shop.kernel.model.ids.ProductId;
import sample.shop.kernel.model.money.Money;
import sample.shop.orders.infrastructure.log.OrderLog;

public record Order(OrderId id, List<ProductId> products, Money total) {
  public Order {
    OrderLog.created(id);
  }
}
