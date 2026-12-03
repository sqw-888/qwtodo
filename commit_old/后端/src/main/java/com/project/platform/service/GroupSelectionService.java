package com.project.platform.service;

import com.project.platform.dto.GroupSelectionRequest;
import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import com.project.platform.vo.GroupOrderView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
public class GroupSelectionService {
    private final GroupOrderMapper groups;
    private final GroupSelectionMapper items;
    private final GroupOrderService orders;
    public GroupSelectionService(GroupOrderMapper groups, GroupSelectionMapper items, GroupOrderService orders) {
        this.groups = groups; this.items = items; this.orders = orders;
    }

    public void requireEditable(String id, Integer userId) {
        GroupOrder group = groups.find(id);
        requireEditable(group, id, userId);
    }

    private void requireEditable(GroupOrder group, String id, Integer userId) {
        if (group == null || groups.isMember(id, userId) == 0) throw new IllegalArgumentException("请先加入拼单再提交餐品");
        if (!"OPEN".equals(group.getStatus())) throw new IllegalArgumentException("清单已锁定，不能再修改餐品");
        if (group.getDeadline() != null && !group.getDeadline().isAfter(LocalDateTime.now())) throw new IllegalArgumentException("已过截止时间，不能再修改餐品");
    }

    @Transactional
    public GroupOrderView.Detail save(String id, Integer userId, String itemId, GroupSelectionRequest.Item request) {
        requireEditable(groups.lock(id), id, userId);
        GroupSelection item;
        if (itemId == null) {
            if (items.list(id).size() >= 300) throw new IllegalArgumentException("本单餐品条目已达300条，请合并同款数量");
            item = new GroupSelection(); item.setId(UUID.randomUUID().toString()); item.setGroupId(id); item.setUserId(userId);
        } else item = own(id, userId, itemId, request.version());
        item.setName(text(request.name(), 80, true));
        item.setSpecification(text(request.specification(), 120, false));
        if (request.quantity() == null || request.quantity().signum() <= 0 || request.quantity().compareTo(new java.math.BigDecimal("99")) > 0
                || request.quantity().stripTrailingZeros().scale() > 0) throw new IllegalArgumentException("数量需为1至99的整数");
        int quantity = request.quantity().intValueExact();
        item.setQuantity(quantity);
        long cents = BillCalculator.cents(request.unitPrice(), "参考单价");
        if (cents * quantity > 999999) throw new IllegalArgumentException("该餐品参考小计不能超过9999.99元");
        item.setUnitPrice(BillCalculator.money(cents));
        if (itemId == null) items.insert(item); else items.update(item);
        return orders.detail(id, userId);
    }

    @Transactional
    public GroupOrderView.Detail delete(String id, Integer userId, String itemId, Integer version) {
        requireEditable(groups.lock(id), id, userId);
        own(id, userId, itemId, version);
        items.delete(id, itemId);
        return orders.detail(id, userId);
    }

    private GroupSelection own(String id, Integer userId, String itemId, Integer version) {
        GroupSelection item = items.find(id, itemId);
        if (item == null || !item.getUserId().equals(userId)) throw new IllegalArgumentException("只能修改或删除自己提交的餐品");
        if (!Objects.equals(item.getVersion(), version)) throw new IllegalArgumentException("餐品已更新，请刷新后重新修改");
        return item;
    }

    private String text(String value, int max, boolean required) {
        String text = value == null ? "" : value.trim().replaceAll("[\\r\\n]+", " ");
        if ((required && text.isBlank()) || text.length() > max) throw new IllegalArgumentException(required ? "餐品名称需为1至80字" : "规格口味不能超过120字");
        return text;
    }
}
