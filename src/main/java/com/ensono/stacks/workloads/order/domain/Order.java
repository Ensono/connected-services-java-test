package com.ensono.stacks.workloads.order.domain;

import com.ensono.stacks.workloads.order.exception.InvalidOrderStateException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {

  @Id private UUID id;

  @Column(nullable = false)
  private UUID customerId;

  @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("lineNumber ASC")
  private List<OrderItem> items = new ArrayList<>();

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal totalPrice;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private OrderStatus status;

  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @Version private Long version;

  public Order(UUID customerId, Instant createdAt) {
    this.id = UUID.randomUUID();
    this.customerId = customerId;
    this.createdAt = createdAt;
    this.status = OrderStatus.CREATED;
    this.totalPrice = BigDecimal.ZERO;
  }

  public List<OrderItem> getItems() {
    return Collections.unmodifiableList(items);
  }

  public void addItem(OrderItem item) {
    item.setOrder(this);
    item.setLineNumber(items.size() + 1);
    items.add(item);
  }

  public void setTotalPrice(BigDecimal totalPrice) {
    this.totalPrice = totalPrice;
  }

  public void cancel() {
    if (status != OrderStatus.CREATED) {
      throw new InvalidOrderStateException(id, status, OrderStatus.CANCELLED);
    }
    status = OrderStatus.CANCELLED;
  }
}
