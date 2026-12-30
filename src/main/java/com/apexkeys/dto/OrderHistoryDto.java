package com.apexkeys.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.apexkeys.entity.Cart;

public record OrderHistoryDto(
        Long id,
        Long userId,
        String totalAmount,
        OffsetDateTime createdAt,
        OffsetDateTime checkedOutAt,
        List<OrderItemDto> items) {
    public static OrderHistoryDto fromEntity(Cart cart) {
        List<OrderItemDto> mappedItems = cart.getItems().stream()
                .map(OrderItemDto::fromEntity)
                .toList();
        return new OrderHistoryDto(
                cart.getId(),
                cart.getUserId(),
                cart.getTotalAmount(),
                cart.getCreatedAt(),
                cart.getCheckedOutAt(),
                mappedItems);
    }
}