package com.project.platform.vo;

import com.project.platform.entity.*;
import java.math.BigDecimal;
import java.util.List;

public final class GroupBillView {
    private GroupBillView() {}
    public record Detail(GroupBill bill, List<GroupBillShare> shares, List<GroupBillEvent> events) {}
    public record OcrItem(String name, BigDecimal amount) {}
    public record AssignedItem(String name, BigDecimal amount, Integer userId) {}
    public record Recognition(String text, BigDecimal actualAmount, BigDecimal discountAmount,
                              BigDecimal deliveryFee, BigDecimal packagingAmount,
                              List<OcrItem> items, List<String> warnings, List<AssignedItem> assignedItems) {
        public Recognition(String text, BigDecimal actualAmount, BigDecimal discountAmount, BigDecimal deliveryFee,
                           BigDecimal packagingAmount, List<OcrItem> items, List<String> warnings) {
            this(text, actualAmount, discountAmount, deliveryFee, packagingAmount, items, warnings, List.of());
        }
    }
}
