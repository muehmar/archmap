package sample.shop.kernel.model.money;

public record Money(long cents) {
  public Money plus(Money other) {
    return new Money(cents + other.cents);
  }
}
