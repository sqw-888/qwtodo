package com.project.platform.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class GroupBill {
    private String id;
    private String groupId;
    private Integer version;
    private String status;
    private BigDecimal actualAmount;
    private BigDecimal discountAmount;
    private BigDecimal deliveryFee;
    private String receivingInstructions;
    private Boolean reconciliationStarted;
    private LocalDateTime createdAt;
}
