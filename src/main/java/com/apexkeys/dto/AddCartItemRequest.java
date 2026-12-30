package com.apexkeys.dto;

public record AddCartItemRequest(
        String productId,
        String title,
        String unitPrice,
        Integer quantity,
        String imageUrl) {
}
