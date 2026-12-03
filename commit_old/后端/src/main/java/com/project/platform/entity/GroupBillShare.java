package com.project.platform.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class GroupBillShare {
    private String billId;
    private Integer userId;
    private String displayName;
    private String itemsText;
    private BigDecimal foodAmount;
    private BigDecimal packagingAmount;
    private BigDecimal discountShare;
    private BigDecimal deliveryShare;
    private BigDecimal payableAmount;
    private LocalDateTime confirmedAt;
    private String disputeNote;
    private LocalDateTime transferMarkedAt;
    private String transferNote;
    private LocalDateTime receivedAt;
}
