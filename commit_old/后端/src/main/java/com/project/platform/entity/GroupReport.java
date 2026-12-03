package com.project.platform.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class GroupReport {
    private String id;
    private String groupId;
    private String shopName;
    private String billId;
    private Integer billVersion;
    private Integer reporterId;
    private String reporterName;
    private Integer targetId;
    private String targetName;
    private BigDecimal amount;
    private String reason;
    private String status;
    private String resolution;
    private Integer operatorId;
    private String operatorName;
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
