package com.ensono.stacks.workloads.order.exception;

import java.util.UUID;
import lombok.Getter;

@Getter
public class OrderNotFoundException extends RuntimeException {

  private final UUID orderId;

  public OrderNotFoundException(UUID orderId) {
    super("Order with id '%s' was not found".formatted(orderId));
    this.orderId = orderId;
  }
}
