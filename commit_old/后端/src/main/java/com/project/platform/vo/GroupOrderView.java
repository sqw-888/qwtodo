package com.project.platform.vo;

import com.project.platform.entity.GroupOrder;
import com.project.platform.entity.GroupSelection;
import java.time.LocalDateTime;
import java.util.List;

public final class GroupOrderView {
    private GroupOrderView() {}

    public record Summary(String id, Integer ownerId, String ownerName, String shopName,
                          String demand, String pickupPoint, String status,
                          int memberCount, LocalDateTime createdAt, LocalDateTime deadline) {}
    public record Member(Integer userId, String displayName, LocalDateTime joinedAt) {}
    public record Detail(GroupOrder order, List<Member> members, List<GroupSelection> items) {}
}
