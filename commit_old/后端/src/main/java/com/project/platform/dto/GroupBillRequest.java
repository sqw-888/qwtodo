package com.project.platform.dto;

import java.math.BigDecimal;
import java.util.List;

public final class GroupBillRequest {
    private GroupBillRequest() {}
    public record Item(Integer userId, String name, BigDecimal amount) {}
    public record Packaging(Integer userId, BigDecimal amount) {}
    public record Publish(Integer expectedVersion, String platform, BigDecimal actualAmount, String orderTail,
                          List<Item> items, List<Packaging> packaging, BigDecimal discountAmount,
                          BigDecimal deliveryFee, String receivingInstructions) {}
    public record Action(Integer version, String note) {}
    public record Receipt(Integer version, Integer userId, String note) {}
}
