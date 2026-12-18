package com.ensono.stacks.workloads.order.mappers;

import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderDTO;
import com.ensono.stacks.workloads.order.api.v1.dto.response.OrderItemDTO;
import com.ensono.stacks.workloads.order.domain.Order;
import com.ensono.stacks.workloads.order.domain.OrderItem;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper
public interface OrderMapper {

  OrderDTO toDto(Order order);

  OrderItemDTO toDto(OrderItem orderItem);

  List<OrderDTO> toDtos(List<Order> orders);
}
