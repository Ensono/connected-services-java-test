package com.ensono.stacks.workloads.order.api.v1.dto.response;

import com.ensono.stacks.workloads.order.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDTO(
    UUID id,
    UUID customerId,
    List<OrderItemDTO> items,
    BigDecimal totalPrice,
    OrderStatus status,
    Instant createdAt) {}
