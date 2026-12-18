package com.ensono.stacks.workloads.order.api.v1;

import com.ensono.stacks.workloads.order.api.v1.dto.request.CreateOrderRequest;
import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderDTO;
import com.ensono.stacks.workloads.order.api.v1.dto.response.ResourceCreatedResponse;
import com.ensono.stacks.workloads.order.service.v1.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping(path = "/v1/orders", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class OrderController {

  private final OrderService orderService;

  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<ResourceCreatedResponse> createOrder(
      @Valid @RequestBody CreateOrderRequest request) {
    ResourceCreatedResponse response = orderService.create(request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(response.id())
            .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/{orderId}")
  public ResponseEntity<OrderDTO> getOrder(@PathVariable UUID orderId) {
    return ResponseEntity.ok(orderService.get(orderId));
  }

  @GetMapping
  public ResponseEntity<List<OrderDTO>> getOrdersForCustomer(@RequestParam UUID customerId) {
    return ResponseEntity.ok(orderService.getByCustomer(customerId));
  }

  @PostMapping("/{orderId}/cancel")
  public ResponseEntity<OrderDTO> cancelOrder(@PathVariable UUID orderId) {
    return ResponseEntity.ok(orderService.cancel(orderId));
  }
}
