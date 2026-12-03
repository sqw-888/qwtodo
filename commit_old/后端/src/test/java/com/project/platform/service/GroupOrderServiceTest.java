package com.project.platform.service;

import com.project.platform.dto.GroupOrderRequest;
import com.project.platform.entity.GroupOrder;
import com.project.platform.mapper.GroupOrderMapper;
import com.project.platform.vo.GroupOrderView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroupOrderServiceTest {
    private GroupOrderMapper mapper;
    private GroupOrderService service;
    private GroupOrder group;

    @BeforeEach void setup() {
        mapper = mock(GroupOrderMapper.class);
        service = new GroupOrderService(mapper, mock(com.project.platform.mapper.GroupSelectionMapper.class));
        group = new GroupOrder(); group.setId("group-1"); group.setOwnerId(1); group.setStatus("OPEN");
        when(mapper.lock("group-1")).thenReturn(group);
        when(mapper.find("group-1")).thenReturn(group);
        when(mapper.isMember("group-1", 1)).thenReturn(1);
        when(mapper.members("group-1")).thenReturn(List.of(
                new GroupOrderView.Member(1, "A", null), new GroupOrderView.Member(2, "B", null)));
    }

    @Test void onlyOwnerCanSaveOrConfirm() {
        assertThrows(IllegalArgumentException.class, () -> service.ready("group-1", 2));
        assertThrows(IllegalArgumentException.class, () -> service.checkout("group-1", 2,
                new GroupOrderRequest.Checkout("", "", null, "")));
        verify(mapper, never()).update(any());
    }

    @Test void outsidersCannotReadOrderDetails() {
        assertThrows(IllegalArgumentException.class, () -> service.detail("group-1", 3));
    }

    @Test void savingLinksAndDraftDoesNotMarkOrdered() {
        service.checkout("group-1", 1, new GroupOrderRequest.Checkout(
                "店铺 https://dpurl.cn/123", "", new BigDecimal("35.20"), "8821"));
        assertEquals("OPEN", group.getStatus());
        assertEquals("https://dpurl.cn/123", group.getMeituanUrl());
        assertEquals(new BigDecimal("35.20"), group.getDraftActualAmount());
        assertNull(group.getActualAmount());
    }

    @Test void needsTwoMembersBeforeLocking() {
        when(mapper.members("group-1")).thenReturn(List.of(new GroupOrderView.Member(1, "A", null)));
        assertThrows(IllegalArgumentException.class, () -> service.ready("group-1", 1));
        assertEquals("OPEN", group.getStatus());
    }

    @Test void onePartnerIsEnoughToConfirmAndRecordTheOrder() {
        // setup中的成员只有发起人和一位搭子，不需要等待其他人。
        service.ready("group-1", 1);
        assertEquals("READY", group.getStatus());
        service.ordered("group-1", 1,
                new GroupOrderRequest.Ordered("taobao", new BigDecimal("24.00"), "1201"));
        assertEquals("ORDERED", group.getStatus());
        assertEquals(new BigDecimal("24.00"), group.getActualAmount());
    }

    @Test void moreThanSixPeopleCanJoinBeforeTheOwnerConfirms() {
        List<GroupOrderView.Member> members = new ArrayList<>();
        for (int userId = 1; userId <= 6; userId++) {
            members.add(new GroupOrderView.Member(userId, "同学" + userId, null));
        }
        when(mapper.members("group-1")).thenAnswer(invocation -> List.copyOf(members));
        doAnswer(invocation -> {
            members.add(new GroupOrderView.Member(7, "同学7", null));
            return null;
        }).when(mapper).join("group-1", 7);
        when(mapper.isMember("group-1", 7)).thenAnswer(invocation -> members.size() > 6 ? 1 : 0);
        assertEquals(7, service.join("group-1", 7).members().size());
        service.ready("group-1", 1);
        assertEquals("READY", group.getStatus());
    }

    @Test void lockedGroupRejectsNewMembers() {
        group.setStatus("READY");
        assertThrows(IllegalArgumentException.class, () -> service.join("group-1", 3));
        verify(mapper, never()).join(anyString(), anyInt());
    }

    @Test void existingMemberCanReenterWithoutDuplicateJoin() {
        group.setStatus("READY");
        assertEquals(group, service.join("group-1", 1).order());
        verify(mapper, never()).join(anyString(), anyInt());
    }

    @Test void expiredGroupRejectsNewMembersButAllowsExistingMembersAndOwnerToConfirm() {
        group.setDeadline(java.time.LocalDateTime.now().minusMinutes(1));
        assertThrows(IllegalArgumentException.class, () -> service.join("group-1", 3));
        assertEquals(group, service.join("group-1", 1).order());
        service.ready("group-1", 1); assertEquals("READY", group.getStatus());
    }

    @Test void explicitConfirmationRequiredForOrderedState() {
        assertThrows(IllegalArgumentException.class, () -> service.ordered("group-1", 1,
                new GroupOrderRequest.Ordered("meituan", new BigDecimal("30"), "")));
        service.ready("group-1", 1);
        service.ordered("group-1", 1, new GroupOrderRequest.Ordered("meituan", new BigDecimal("30.50"), "8821"));
        assertEquals("ORDERED", group.getStatus());
        assertEquals(new BigDecimal("30.50"), group.getActualAmount());
        assertThrows(IllegalArgumentException.class, () -> service.checkout("group-1", 1,
                new GroupOrderRequest.Checkout("", "", null, "")));
    }

    @Test void rejectsNegativeAndOverPreciseAmounts() {
        group.setStatus("READY");
        for (String value : List.of("0", "-1", "10000", "1.001")) {
            assertThrows(IllegalArgumentException.class, () -> service.ordered("group-1", 1,
                    new GroupOrderRequest.Ordered("taobao", new BigDecimal(value), "")));
        }
        verify(mapper, never()).update(any());
    }
}
