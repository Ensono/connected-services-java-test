package com.ensono.stacks.workloads.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ensono.stacks.workloads.order.exception.InvalidOrderStateException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("Unit")
class OrderTest {

  @Test
  void newOrderIsCreatedWithGeneratedIdAndCreatedStatus() {
    UUID customerId = UUID.randomUUID();
    Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");

    Order order = new Order(customerId, createdAt);

    assertThat(order.getId()).isNotNull();
    assertThat(order.getCustomerId()).isEqualTo(customerId);
    assertThat(order.getCreatedAt()).isEqualTo(createdAt);
    assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    assertThat(order.getItems()).isEmpty();
  }

  @Test
  void addItemLinksItemToOrderAndAssignsLineNumbers() {
    Order order = new Order(UUID.randomUUID(), Instant.now());
    OrderItem first = new OrderItem("SKU-1", 2, new BigDecimal("5.00"), new BigDecimal("10.00"));
    OrderItem second = new OrderItem("SKU-2", 1, new BigDecimal("1.00"), new BigDecimal("1.00"));

    order.addItem(first);
    order.addItem(second);

    assertThat(order.getItems()).containsExactly(first, second);
    assertThat(first.getOrder()).isSameAs(order);
    assertThat(first.getLineNumber()).isEqualTo(1);
    assertThat(second.getLineNumber()).isEqualTo(2);
  }

  @Test
  void cancelChangesStatusToCancelled() {
    Order order = new Order(UUID.randomUUID(), Instant.now());

    order.cancel();

    assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
  }

  @Test
  void cancellingAnAlreadyCancelledOrderIsRejected() {
    Order order = new Order(UUID.randomUUID(), Instant.now());
    order.cancel();

    assertThatThrownBy(order::cancel)
        .isInstanceOf(InvalidOrderStateException.class)
        .hasMessageContaining("CANCELLED");
    assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
  }
}
