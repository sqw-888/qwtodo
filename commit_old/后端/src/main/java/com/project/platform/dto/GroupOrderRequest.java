package com.project.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class GroupOrderRequest {
    private GroupOrderRequest() {}

    public record Create(String shopName, String demand, String pickupPoint, String meituanUrl,
                         String taobaoUrl, @com.fasterxml.jackson.annotation.JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime deadline) {
        public Create(String shopName, String demand, String pickupPoint) { this(shopName, demand, pickupPoint, "", "", null); }
    }
    public record Checkout(String meituanUrl, String taobaoUrl,
                           BigDecimal draftActualAmount, String draftOrderTail) {}
    public record Ordered(String platform, BigDecimal actualAmount, String orderTail) {}
}
