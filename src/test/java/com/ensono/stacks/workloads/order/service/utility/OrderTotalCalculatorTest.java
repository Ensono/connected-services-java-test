package com.ensono.stacks.workloads.order.service.utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("Unit")
class OrderTotalCalculatorTest {

  private final OrderTotalCalculator calculator = new OrderTotalCalculator();

  @ParameterizedTest
  @CsvSource({"9.99, 1, 9.99", "9.99, 3, 29.97", "0.10, 3, 0.30", "1, 7, 7.00", "12.5, 2, 25.00"})
  void calculatesLineTotalAsUnitPriceMultipliedByQuantity(
      String unitPrice, int quantity, String expected) {
    BigDecimal lineTotal = calculator.calculateLineTotal(new BigDecimal(unitPrice), quantity);

    assertThat(lineTotal).isEqualByComparingTo(expected);
    assertThat(lineTotal.scale()).isEqualTo(2);
  }

  @Test
  void avoidsFloatingPointErrorsInLineTotals() {
    assertThat(calculator.calculateLineTotal(new BigDecimal("0.10"), 3)).isEqualTo("0.30");
  }

  @Test
  void rejectsQuantityLessThanOne() {
    assertThatThrownBy(() -> calculator.calculateLineTotal(BigDecimal.ONE, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsNegativeUnitPrice() {
    assertThatThrownBy(() -> calculator.calculateLineTotal(new BigDecimal("-1.00"), 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsNullUnitPrice() {
    assertThatThrownBy(() -> calculator.calculateLineTotal(null, 1))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void sumsLineTotalsIntoOrderTotal() {
    List<BigDecimal> lineTotals =
        List.of(new BigDecimal("29.97"), new BigDecimal("0.30"), new BigDecimal("100.00"));

    BigDecimal total = calculator.calculateOrderTotal(lineTotals, Function.identity());

    assertThat(total).isEqualTo("130.27");
  }

  @Test
  void returnsZeroTotalForNoLines() {
    assertThat(calculator.calculateOrderTotal(List.<BigDecimal>of(), Function.identity()))
        .isEqualTo("0.00");
  }
}
