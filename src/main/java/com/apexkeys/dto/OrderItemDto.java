package com.apexkeys.dto;

import com.apexkeys.entity.CartItem;

public record OrderItemDto(
        Long id,
        String externalId,
        String title,
        String unitPrice,
        Integer quantity,
        String imageUrl) {
    public static OrderItemDto fromEntity(CartItem item) {
        return new OrderItemDto(
                item.getId(),
                item.getExternalId(),
                item.getTitle(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getImageUrl());
    }
}
