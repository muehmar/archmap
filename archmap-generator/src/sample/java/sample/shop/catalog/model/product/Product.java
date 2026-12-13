package sample.shop.catalog.model.product;

import sample.shop.kernel.model.ids.ProductId;
import sample.shop.kernel.model.money.Money;

public record Product(ProductId id, String name, Money price) {}
