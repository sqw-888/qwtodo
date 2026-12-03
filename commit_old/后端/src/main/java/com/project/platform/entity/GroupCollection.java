package com.project.platform.entity;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter @Setter
public class GroupCollection {
    private String groupId;
    private byte[] imagePng;
    private LocalDateTime updatedAt;
}
