package com.apexkeys.dto;

public record AddCartItemRequest(
                String externalId,
                String title,
                String unitPrice,
                Integer quantity,
                String imageUrl) {
}
