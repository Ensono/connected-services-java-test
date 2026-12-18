package com.ensono.stacks.workloads.order.service.utility;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class OrderTotalCalculator {

  static final int MONETARY_SCALE = 2;

  public BigDecimal calculateLineTotal(BigDecimal unitPrice, int quantity) {
    Objects.requireNonNull(unitPrice, "unitPrice must not be null");
    if (quantity < 1) {
      throw new IllegalArgumentException("quantity must be at least 1");
    }
    if (unitPrice.signum() < 0) {
      throw new IllegalArgumentException("unitPrice must not be negative");
    }
    return unitPrice
        .multiply(BigDecimal.valueOf(quantity))
        .setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
  }

  public <T> BigDecimal calculateOrderTotal(
      Collection<T> lines, Function<T, BigDecimal> lineTotalExtractor) {
    return lines.stream()
        .map(lineTotalExtractor)
        .reduce(BigDecimal.ZERO, BigDecimal::add)
        .setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
  }
}
