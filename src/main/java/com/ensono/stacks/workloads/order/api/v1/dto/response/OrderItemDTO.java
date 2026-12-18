package com.ensono.stacks.workloads.order.api.v1.dto.response;

import java.math.BigDecimal;

public record OrderItemDTO(
    String productId, int quantity, BigDecimal unitPrice, BigDecimal totalPrice) {}
