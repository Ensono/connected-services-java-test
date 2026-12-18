package com.ensono.stacks.workloads.order.service.v1;

import com.ensono.stacks.workloads.order.api.v1.dto.request.CreateOrderItemRequest;
import com.ensono.stacks.workloads.order.api.v1.dto.request.CreateOrderRequest;
import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderDTO;
import com.ensono.stacks.workloads.order.api.v1.dto.response.ResourceCreatedResponse;
import com.ensono.stacks.workloads.order.domain.Order;
import com.ensono.stacks.workloads.order.domain.OrderItem;
import com.ensono.stacks.workloads.order.exception.OrderNotFoundException;
import com.ensono.stacks.workloads.order.mappers.OrderMapper;
import com.ensono.stacks.workloads.order.repository.OrderRepository;
import com.ensono.stacks.workloads.order.service.utility.OrderTotalCalculator;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

  private final OrderRepository orderRepository;
  private final OrderMapper orderMapper;
  private final OrderTotalCalculator orderTotalCalculator;
  private final Clock clock;

  @Transactional
  public ResourceCreatedResponse create(CreateOrderRequest request) {
    Order order =
        new Order(request.customerId(), Instant.now(clock).truncatedTo(ChronoUnit.MICROS));

    for (CreateOrderItemRequest itemRequest : request.items()) {
      order.addItem(toOrderItem(itemRequest));
    }
    order.setTotalPrice(
        orderTotalCalculator.calculateOrderTotal(order.getItems(), OrderItem::getTotalPrice));

    Order saved = orderRepository.save(order);
    return new ResourceCreatedResponse(saved.getId());
  }

  @Transactional(readOnly = true)
  public OrderDTO get(UUID orderId) {
    return orderMapper.toDto(findOrder(orderId));
  }

  @Transactional(readOnly = true)
  public List<OrderDTO> getByCustomer(UUID customerId) {
    return orderMapper.toDtos(orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId));
  }

  @Transactional
  public OrderDTO cancel(UUID orderId) {
    Order order = findOrder(orderId);
    order.cancel();
    return orderMapper.toDto(orderRepository.save(order));
  }

  private Order findOrder(UUID orderId) {
    return orderRepository
        .findWithItemsById(orderId)
        .orElseThrow(() -> new OrderNotFoundException(orderId));
  }

  private OrderItem toOrderItem(CreateOrderItemRequest itemRequest) {
    return new OrderItem(
        itemRequest.productId(),
        itemRequest.quantity(),
        itemRequest.unitPrice(),
        orderTotalCalculator.calculateLineTotal(itemRequest.unitPrice(), itemRequest.quantity()));
  }
}
