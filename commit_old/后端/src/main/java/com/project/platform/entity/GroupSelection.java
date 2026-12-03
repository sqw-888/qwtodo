package com.project.platform.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 成员自己提交的选餐意向，金额为参考单价，并非已支付。 */
@Data
public class GroupSelection {
    private String id;
    private String groupId;
    private Integer userId;
    private String displayName;
    private String name;
    private String specification;
    private Integer quantity;
    private BigDecimal unitPrice;
    private Integer version;
    private LocalDateTime createdAt;
}
