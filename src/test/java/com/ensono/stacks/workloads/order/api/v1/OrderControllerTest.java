package com.ensono.stacks.workloads.order.api.v1;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ensono.stacks.workloads.order.api.v1.dto.request.CreateOrderRequest;
import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderDTO;
import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderItemDTO;
import com.ensono.stacks.workloads.order.api.v1.dto.response.ResourceCreatedResponse;
import com.ensono.stacks.workloads.order.domain.OrderStatus;
import com.ensono.stacks.workloads.order.exception.InvalidOrderStateException;
import com.ensono.stacks.workloads.order.exception.OrderNotFoundException;
import com.ensono.stacks.workloads.order.service.v1.OrderService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Tag("Unit")
@WebMvcTest(OrderController.class)
class OrderControllerTest {

  private static final String ORDERS_URL = "/v1/orders";
  private static final UUID CUSTOMER_ID = UUID.fromString("6f1c7a3e-0a6b-4f7e-9d3e-2b1f0c9a8e71");

  @Autowired private MockMvc mockMvc;

  @MockitoBean private OrderService orderService;

  @Test
  void createOrderReturnsCreatedWithLocation() throws Exception {
    UUID orderId = UUID.randomUUID();
    when(orderService.create(any(CreateOrderRequest.class)))
        .thenReturn(new ResourceCreatedResponse(orderId));

    mockMvc
        .perform(post(ORDERS_URL).contentType(MediaType.APPLICATION_JSON).content(validRequest()))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", endsWith("/v1/orders/" + orderId)))
        .andExpect(jsonPath("$.id").value(orderId.toString()));
  }

  @Test
  void createOrderRejectsMissingCustomerId() throws Exception {
    String body =
        """
        {"items": [{"productId": "SKU-1", "quantity": 1, "unitPrice": 9.99}]}
        """;

    expectValidationError(body, "customerId");
  }

  @Test
  void createOrderRejectsEmptyItems() throws Exception {
    String body =
        """
        {"customerId": "%s", "items": []}
        """
            .formatted(CUSTOMER_ID);

    expectValidationError(body, "items");
  }

  @Test
  void createOrderRejectsBlankProductId() throws Exception {
    expectValidationError(requestWithItem("\" \"", "1", "9.99"), "items[0].productId");
  }

  @ParameterizedTest(name = "quantity {0}")
  @CsvSource({"0", "-1", "1001", "null"})
  void createOrderRejectsInvalidQuantities(String quantity) throws Exception {
    expectValidationError(requestWithItem("\"SKU-1\"", quantity, "9.99"), "items[0].quantity");
  }

  @Test
  void createOrderRejectsFractionalQuantity() throws Exception {
    mockMvc
        .perform(
            post(ORDERS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestWithItem("\"SKU-1\"", "1.5", "9.99")))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(orderService);
  }

  @ParameterizedTest(name = "unitPrice {0}")
  @CsvSource({"0", "0.00", "-5.00", "9.999", "123456789.00", "null"})
  void createOrderRejectsInvalidPrices(String unitPrice) throws Exception {
    expectValidationError(requestWithItem("\"SKU-1\"", "1", unitPrice), "items[0].unitPrice");
  }

  @Test
  void createOrderRejectsMalformedJson() throws Exception {
    mockMvc
        .perform(post(ORDERS_URL).contentType(MediaType.APPLICATION_JSON).content("{not-json"))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(orderService);
  }

  @Test
  void getOrderReturnsOrder() throws Exception {
    OrderDTO order = sampleOrder(OrderStatus.CREATED);
    when(orderService.get(order.id())).thenReturn(order);

    mockMvc
        .perform(get(ORDERS_URL + "/{id}", order.id()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(order.id().toString()))
        .andExpect(jsonPath("$.customerId").value(CUSTOMER_ID.toString()))
        .andExpect(jsonPath("$.status").value("CREATED"))
        .andExpect(jsonPath("$.totalPrice").value(29.97))
        .andExpect(jsonPath("$.createdAt").value("2026-03-01T09:30:00Z"))
        .andExpect(jsonPath("$.items[0].productId").value("SKU-1"))
        .andExpect(jsonPath("$.items[0].quantity").value(3))
        .andExpect(jsonPath("$.items[0].unitPrice").value(9.99))
        .andExpect(jsonPath("$.items[0].totalPrice").value(29.97));
  }

  @Test
  void getOrderReturnsNotFoundForMissingOrder() throws Exception {
    UUID orderId = UUID.randomUUID();
    when(orderService.get(orderId)).thenThrow(new OrderNotFoundException(orderId));

    mockMvc
        .perform(get(ORDERS_URL + "/{id}", orderId))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(404))
        .andExpect(jsonPath("$.title").value("Order not found"));
  }

  @Test
  void getOrderReturnsBadRequestForInvalidId() throws Exception {
    mockMvc.perform(get(ORDERS_URL + "/not-a-uuid")).andExpect(status().isBadRequest());

    verifyNoInteractions(orderService);
  }

  @Test
  void getOrdersForCustomerReturnsOrders() throws Exception {
    OrderDTO order = sampleOrder(OrderStatus.CREATED);
    when(orderService.getByCustomer(CUSTOMER_ID)).thenReturn(List.of(order));

    mockMvc
        .perform(get(ORDERS_URL).param("customerId", CUSTOMER_ID.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].id").value(order.id().toString()));
  }

  @Test
  void getOrdersForCustomerRequiresCustomerId() throws Exception {
    mockMvc.perform(get(ORDERS_URL)).andExpect(status().isBadRequest());

    verifyNoInteractions(orderService);
  }

  @Test
  void cancelOrderReturnsCancelledOrder() throws Exception {
    OrderDTO cancelled = sampleOrder(OrderStatus.CANCELLED);
    when(orderService.cancel(cancelled.id())).thenReturn(cancelled);

    mockMvc
        .perform(post(ORDERS_URL + "/{id}/cancel", cancelled.id()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"));
  }

  @Test
  void cancelOrderReturnsConflictWhenAlreadyCancelled() throws Exception {
    UUID orderId = UUID.randomUUID();
    when(orderService.cancel(orderId))
        .thenThrow(
            new InvalidOrderStateException(orderId, OrderStatus.CANCELLED, OrderStatus.CANCELLED));

    mockMvc
        .perform(post(ORDERS_URL + "/{id}/cancel", orderId))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409));
  }

  @Test
  void cancelOrderReturnsConflictOnConcurrentModification() throws Exception {
    UUID orderId = UUID.randomUUID();
    when(orderService.cancel(orderId))
        .thenThrow(new OptimisticLockingFailureException("stale order"));

    mockMvc
        .perform(post(ORDERS_URL + "/{id}/cancel", orderId))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.title").value("Concurrent modification"));
  }

  @Test
  void cancelOrderReturnsNotFoundForMissingOrder() throws Exception {
    UUID orderId = UUID.randomUUID();
    when(orderService.cancel(orderId)).thenThrow(new OrderNotFoundException(orderId));

    mockMvc
        .perform(post(ORDERS_URL + "/{id}/cancel", orderId))
        .andExpect(status().isNotFound());
  }

  private void expectValidationError(String body, String field) throws Exception {
    mockMvc
        .perform(post(ORDERS_URL).contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("Invalid request"))
        .andExpect(jsonPath("$.errors[*].field", hasItem(field)));

    verifyNoInteractions(orderService);
  }

  private static String validRequest() {
    return requestWithItem("\"SKU-1\"", "3", "9.99");
  }

  private static String requestWithItem(String productId, String quantity, String unitPrice) {
    return """
        {
          "customerId": "%s",
          "items": [{"productId": %s, "quantity": %s, "unitPrice": %s}]
        }
        """
        .formatted(CUSTOMER_ID, productId, quantity, unitPrice);
  }

  private static OrderDTO sampleOrder(OrderStatus status) {
    return new OrderDTO(
        UUID.randomUUID(),
        CUSTOMER_ID,
        List.of(
            new OrderItemDTO("SKU-1", 3, new BigDecimal("9.99"), new BigDecimal("29.97"))),
        new BigDecimal("29.97"),
        status,
        Instant.parse("2026-03-01T09:30:00Z"));
  }
}
