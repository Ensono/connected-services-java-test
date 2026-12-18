package com.ensono.stacks.workloads.order.service.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ensono.stacks.workloads.order.api.v1.dto.request.CreateOrderItemRequest;
import com.ensono.stacks.workloads.order.api.v1.dto.request.CreateOrderRequest;
import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderDTO;
import com.ensono.stacks.workloads.order.api.v1.dto.response.ResourceCreatedResponse;
import com.ensono.stacks.workloads.order.domain.Order;
import com.ensono.stacks.workloads.order.domain.OrderItem;
import com.ensono.stacks.workloads.order.domain.OrderStatus;
import com.ensono.stacks.workloads.order.exception.InvalidOrderStateException;
import com.ensono.stacks.workloads.order.exception.OrderNotFoundException;
import com.ensono.stacks.workloads.order.mappers.OrderMapper;
import com.ensono.stacks.workloads.order.mappers.OrderMapperImpl;
import com.ensono.stacks.workloads.order.repository.OrderRepository;
import com.ensono.stacks.workloads.order.service.utility.OrderTotalCalculator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("Unit")
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

  private static final Instant NOW = Instant.parse("2026-03-01T09:30:00Z");

  @Mock private OrderRepository orderRepository;

  private final OrderMapper orderMapper = new OrderMapperImpl();

  private OrderService orderService;

  @BeforeEach
  void setUp() {
    orderService =
        new OrderService(
            orderRepository,
            orderMapper,
            new OrderTotalCalculator(),
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void createPersistsOrderWithCalculatedTotals() {
    UUID customerId = UUID.randomUUID();
    CreateOrderRequest request =
        new CreateOrderRequest(
            customerId,
            List.of(
                new CreateOrderItemRequest("SKU-1", 3, new BigDecimal("9.99")),
                new CreateOrderItemRequest("SKU-2", 1, new BigDecimal("15.50"))));
    when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ResourceCreatedResponse response = orderService.create(request);

    ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
    verify(orderRepository).save(captor.capture());
    Order saved = captor.getValue();

    assertThat(response.id()).isEqualTo(saved.getId());
    assertThat(saved.getCustomerId()).isEqualTo(customerId);
    assertThat(saved.getStatus()).isEqualTo(OrderStatus.CREATED);
    assertThat(saved.getCreatedAt()).isEqualTo(NOW);
    assertThat(saved.getItems())
        .extracting(OrderItem::getProductId, OrderItem::getQuantity, OrderItem::getTotalPrice)
        .containsExactly(
            tuple("SKU-1", 3, new BigDecimal("29.97")),
            tuple("SKU-2", 1, new BigDecimal("15.50")));
    assertThat(saved.getTotalPrice()).isEqualTo("45.47");
  }

  @Test
  void getReturnsMappedOrder() {
    Order order = orderWithSingleItem();
    when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));

    OrderDTO result = orderService.get(order.getId());

    assertThat(result.id()).isEqualTo(order.getId());
    assertThat(result.customerId()).isEqualTo(order.getCustomerId());
    assertThat(result.status()).isEqualTo(OrderStatus.CREATED);
    assertThat(result.totalPrice()).isEqualTo("10.00");
    assertThat(result.createdAt()).isEqualTo(NOW);
    assertThat(result.items()).singleElement().satisfies(item -> {
      assertThat(item.productId()).isEqualTo("SKU-1");
      assertThat(item.quantity()).isEqualTo(2);
      assertThat(item.unitPrice()).isEqualTo("5.00");
      assertThat(item.totalPrice()).isEqualTo("10.00");
    });
  }

  @Test
  void getThrowsWhenOrderDoesNotExist() {
    UUID orderId = UUID.randomUUID();
    when(orderRepository.findWithItemsById(orderId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> orderService.get(orderId))
        .isInstanceOf(OrderNotFoundException.class)
        .hasMessageContaining(orderId.toString());
  }

  @Test
  void getByCustomerReturnsCustomerOrders() {
    Order order = orderWithSingleItem();
    when(orderRepository.findByCustomerIdOrderByCreatedAtDesc(order.getCustomerId()))
        .thenReturn(List.of(order));

    List<OrderDTO> result = orderService.getByCustomer(order.getCustomerId());

    assertThat(result).extracting(OrderDTO::id).containsExactly(order.getId());
  }

  @Test
  void getByCustomerReturnsEmptyListWhenCustomerHasNoOrders() {
    UUID customerId = UUID.randomUUID();
    when(orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)).thenReturn(List.of());

    assertThat(orderService.getByCustomer(customerId)).isEmpty();
  }

  @Test
  void cancelMarksOrderAsCancelled() {
    Order order = orderWithSingleItem();
    when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));
    when(orderRepository.save(order)).thenReturn(order);

    OrderDTO result = orderService.cancel(order.getId());

    assertThat(result.status()).isEqualTo(OrderStatus.CANCELLED);
    assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
  }

  @Test
  void cancelRejectsAlreadyCancelledOrder() {
    Order order = orderWithSingleItem();
    order.cancel();
    when(orderRepository.findWithItemsById(order.getId())).thenReturn(Optional.of(order));

    assertThatThrownBy(() -> orderService.cancel(order.getId()))
        .isInstanceOf(InvalidOrderStateException.class);
    verify(orderRepository, never()).save(any());
  }

  @Test
  void cancelThrowsWhenOrderDoesNotExist() {
    UUID orderId = UUID.randomUUID();
    when(orderRepository.findWithItemsById(orderId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> orderService.cancel(orderId))
        .isInstanceOf(OrderNotFoundException.class);
    verify(orderRepository, never()).save(any());
  }

  private static Order orderWithSingleItem() {
    Order order = new Order(UUID.randomUUID(), NOW);
    order.addItem(new OrderItem("SKU-1", 2, new BigDecimal("5.00"), new BigDecimal("10.00")));
    order.setTotalPrice(new BigDecimal("10.00"));
    return order;
  }
}
