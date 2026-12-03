package com.project.platform.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class GroupReportEvent {
    private Long id;
    private String reportId;
    private Integer actorId;
    private String actorName;
    private String actorRole;
    private String action;
    private String note;
    private LocalDateTime createdAt;
}
