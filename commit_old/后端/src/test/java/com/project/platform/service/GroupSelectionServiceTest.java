package com.project.platform.service;

import com.project.platform.dto.GroupSelectionRequest;
import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroupSelectionServiceTest {
    GroupOrderMapper groups;
    GroupSelectionMapper items;
    GroupOrderService orders;
    GroupSelectionService service;
    GroupOrder group;
    GroupSelection existing;
    @BeforeEach void setup() {
        groups = mock(GroupOrderMapper.class); items = mock(GroupSelectionMapper.class); orders = mock(GroupOrderService.class);
        service = new GroupSelectionService(groups, items, orders);
        group = new GroupOrder(); group.setId("g"); group.setOwnerId(1); group.setStatus("OPEN");
        when(groups.lock("g")).thenReturn(group); when(groups.find("g")).thenReturn(group);
        when(groups.isMember("g", 1)).thenReturn(1); when(groups.isMember("g", 2)).thenReturn(1);
        when(items.list("g")).thenReturn(List.of());
        existing = new GroupSelection(); existing.setId("item"); existing.setGroupId("g"); existing.setUserId(2); existing.setVersion(3);
        when(items.find("g", "item")).thenReturn(existing);
    }
    GroupSelectionRequest.Item draft(int quantity, String price, Integer version) { return new GroupSelectionRequest.Item("牛肉饭", "微辣", BigDecimal.valueOf(quantity), new BigDecimal(price), version); }
    @Test void newSelectionBelongsToAuthenticatedMemberAndUsesUnitPrice() {
        service.save("g", 2, null, draft(2, "12.30", null));
        var capture = org.mockito.ArgumentCaptor.forClass(GroupSelection.class); verify(items).insert(capture.capture());
        assertEquals(2, capture.getValue().getUserId()); assertEquals(2, capture.getValue().getQuantity());
        assertEquals(new BigDecimal("12.30"), capture.getValue().getUnitPrice());
    }
    @Test void ownerCannotEditAnotherMembersFood() {
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 1, "item", draft(1, "20", 3)));
        assertThrows(IllegalArgumentException.class, () -> service.delete("g", 1, "item", 3));
        verify(items, never()).update(any()); verify(items, never()).delete(anyString(), anyString());
    }
    @Test void staleVersionCannotOverwriteOrDelete() {
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, "item", draft(1, "20", 2)));
        assertThrows(IllegalArgumentException.class, () -> service.delete("g", 2, "item", 2));
        service.save("g", 2, "item", draft(3, "10", 3)); verify(items).update(existing);
    }
    @Test void lockedOrExpiredGroupCannotChangeOrRecognize() {
        group.setStatus("READY");
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, null, draft(1, "20", null)));
        group.setStatus("OPEN"); group.setDeadline(LocalDateTime.now().minusMinutes(1));
        assertThrows(IllegalArgumentException.class, () -> service.delete("g", 2, "item", 3));
        assertThrows(IllegalArgumentException.class, () -> service.requireEditable("g", 2));
    }
    @Test void outsiderAndOtherGroupItemAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 9, null, draft(1, "20", null)));
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, "other-group", draft(1, "20", 1)));
    }
    @Test void rejectsInvalidQuantityMoneyAndOversizeLineSubtotal() {
        for (int quantity : new int[]{0, -1, 100}) assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, null, draft(quantity, "20", null)));
        for (String value : List.of("-1", "1.001", "10000")) assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, null, draft(1, value, null)));
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, null, draft(99, "9999", null)));
        assertThrows(IllegalArgumentException.class, () -> service.save("g", 2, null, new GroupSelectionRequest.Item("牛肉饭", "", new BigDecimal("1.5"), BigDecimal.ONE, null)));
        verify(items, never()).insert(any());
    }
}
