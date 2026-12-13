package sample.shop.catalog.application.browse;

import java.time.Clock;
import java.util.Map;
import sample.shop.catalog.model.product.Product;
import sample.shop.kernel.model.ids.ProductId;

public class Catalog {
  private final Map<ProductId, Product> products;
  private final Clock clock;

  public Catalog(Map<ProductId, Product> products, Clock clock) {
    this.products = products;
    this.clock = clock;
  }

  public Product find(ProductId id) {
    clock.instant();
    return products.get(id);
  }
}
