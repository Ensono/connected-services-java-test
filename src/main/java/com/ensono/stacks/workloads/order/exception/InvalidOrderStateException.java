package com.ensono.stacks.workloads.order.exception;

import com.ensono.stacks.workloads.order.domain.OrderStatus;
import java.util.UUID;
import lombok.Getter;

@Getter
public class InvalidOrderStateException extends RuntimeException {

  private final UUID orderId;
  private final OrderStatus currentStatus;

  public InvalidOrderStateException(
      UUID orderId, OrderStatus currentStatus, OrderStatus requestedStatus) {
    super(
        "Order with id '%s' cannot transition from %s to %s"
            .formatted(orderId, currentStatus, requestedStatus));
    this.orderId = orderId;
    this.currentStatus = currentStatus;
  }
}
