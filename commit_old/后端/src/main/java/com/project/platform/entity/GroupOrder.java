package com.project.platform.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 外部平台拼单，与本站商品订单独立。 */
@Data
public class GroupOrder {
    private String id;
    private Integer ownerId;
    private String shopName;
    private String demand;
    private String pickupPoint;
    private String status;
    private String meituanUrl;
    private String taobaoUrl;
    private BigDecimal draftActualAmount;
    private String draftOrderTail;
    private String orderedPlatform;
    private BigDecimal actualAmount;
    private String orderTail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deadline;
}
