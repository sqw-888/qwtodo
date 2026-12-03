package com.project.platform.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class GroupBillEvent {
    private Long id;
    private String billId;
    private Integer billVersion;
    private Integer actorId;
    private String actorName;
    private Integer targetId;
    private String action;
    private String note;
    private LocalDateTime createdAt;
}
