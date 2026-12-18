package com.ensono.stacks.workloads.order.api.v1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ensono.stacks.workloads.order.repository.OrderRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@Tag("Integration")
@SpringBootTest
@AutoConfigureMockMvc
class OrderIntegrationTest {

  private static final String ORDERS_URL = "/v1/orders";

  @Autowired private MockMvc mockMvc;

  @Autowired private OrderRepository orderRepository;

  @Test
  void createdOrderCanBeRetrievedWithCalculatedTotals() throws Exception {
    UUID customerId = UUID.randomUUID();

    String orderId =
        createOrder(
            """
            {
              "customerId": "%s",
              "items": [
                {"productId": "SKU-1", "quantity": 3, "unitPrice": 9.99},
                {"productId": "SKU-2", "quantity": 2, "unitPrice": 0.10}
              ]
            }
            """
                .formatted(customerId));

    mockMvc
        .perform(get(ORDERS_URL + "/{id}", orderId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(orderId))
        .andExpect(jsonPath("$.customerId").value(customerId.toString()))
        .andExpect(jsonPath("$.status").value("CREATED"))
        .andExpect(jsonPath("$.createdAt").isNotEmpty())
        .andExpect(jsonPath("$.items.length()").value(2))
        .andExpect(jsonPath("$.items[0].productId").value("SKU-1"))
        .andExpect(jsonPath("$.items[0].totalPrice").value(29.97))
        .andExpect(jsonPath("$.items[1].productId").value("SKU-2"))
        .andExpect(jsonPath("$.items[1].totalPrice").value(0.20))
        .andExpect(jsonPath("$.totalPrice").value(30.17));
  }

  @Test
  void ordersCanBeRetrievedForCustomer() throws Exception {
    UUID customerId = UUID.randomUUID();
    String firstOrderId = createOrder(singleItemOrder(customerId));
    String secondOrderId = createOrder(singleItemOrder(customerId));
    createOrder(singleItemOrder(UUID.randomUUID()));

    String response =
        mockMvc
            .perform(get(ORDERS_URL).param("customerId", customerId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(JsonPath.<List<String>>read(response, "$[*].id"))
        .containsExactlyInAnyOrder(firstOrderId, secondOrderId);
  }

  @Test
  void orderCanBeCancelledOnlyOnce() throws Exception {
    String orderId = createOrder(singleItemOrder(UUID.randomUUID()));

    mockMvc
        .perform(post(ORDERS_URL + "/{id}/cancel", orderId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELLED"));

    mockMvc
        .perform(post(ORDERS_URL + "/{id}/cancel", orderId))
        .andExpect(status().isConflict());

    mockMvc
        .perform(get(ORDERS_URL + "/{id}", orderId))
        .andExpect(jsonPath("$.status").value("CANCELLED"));
  }

  @Test
  void missingOrderReturnsNotFound() throws Exception {
    mockMvc
        .perform(get(ORDERS_URL + "/{id}", UUID.randomUUID()))
        .andExpect(status().isNotFound());
  }

  @Test
  void invalidOrderIsNotPersisted() throws Exception {
    long countBefore = orderRepository.count();

    mockMvc
        .perform(
            post(ORDERS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "customerId": "%s",
                      "items": [{"productId": "SKU-1", "quantity": 0, "unitPrice": -1.00}]
                    }
                    """
                        .formatted(UUID.randomUUID())))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(2));

    assertThat(orderRepository.count()).isEqualTo(countBefore);
  }

  @Test
  void healthEndpointIsUp() throws Exception {
    mockMvc
        .perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }

  private String createOrder(String body) throws Exception {
    String response =
        mockMvc
            .perform(post(ORDERS_URL).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(response, "$.id");
  }

  private static String singleItemOrder(UUID customerId) {
    return """
        {
          "customerId": "%s",
          "items": [{"productId": "SKU-1", "quantity": 1, "unitPrice": 5.00}]
        }
        """
        .formatted(customerId);
  }
}
