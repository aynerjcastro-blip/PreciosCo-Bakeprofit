package com.comprasco.bakeprofit.price.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Un periodo de precio de un producto en una tienda, tal como está en {@code prices}: el valor
 * estuvo vigente desde {@code registrationDate} y se vio por última vez en {@code lastSeenAt}
 * (HT-27).
 */
public record PriceHistoryRow(
        Long priceId,
        Long storeId,
        String storeName,
        Boolean storeActive,
        BigDecimal value,
        LocalDateTime registrationDate,
        LocalDateTime lastSeenAt,
        String source,
        String productUrl) {
}
