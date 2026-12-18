package com.ensono.stacks.workloads.order.repository;

import com.ensono.stacks.workloads.order.domain.Order;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, UUID> {

  @EntityGraph(attributePaths = "items")
  Optional<Order> findWithItemsById(UUID id);

  @EntityGraph(attributePaths = "items")
  List<Order> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
