package sample.shop.orders.application.place;

import java.util.List;
import sample.shop.catalog.application.browse.Catalog;
import sample.shop.catalog.model.product.Product;
import sample.shop.kernel.model.ids.OrderId;
import sample.shop.kernel.model.ids.ProductId;
import sample.shop.orders.application.internal.Pricing;
import sample.shop.orders.model.order.Order;

public class PlaceOrder {
  private final Catalog catalog;

  public PlaceOrder(Catalog catalog) {
    this.catalog = catalog;
  }

  public Order place(OrderId id, ProductId productId) {
    Product product = catalog.find(productId);
    return new Order(id, List.of(productId), Pricing.total(product.price()));
  }
}
