package com.project.platform.service;

import com.project.platform.dto.GroupBillRequest;
import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import com.project.platform.vo.GroupOrderView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroupBillServiceTest {
    GroupOrderMapper groups;
    GroupBillMapper bills;
    GroupBillService service;
    GroupReportMapper reports;
    GroupOrder group;
    GroupBill latest;
    Map<String, List<GroupBillShare>> shares;
    List<GroupBillEvent> events;

    @BeforeEach void setup() {
        groups = mock(GroupOrderMapper.class); bills = mock(GroupBillMapper.class);
        reports = mock(GroupReportMapper.class); service = new GroupBillService(groups, bills, reports);
        group = new GroupOrder(); group.setId("g"); group.setOwnerId(1); group.setStatus("READY");
        shares = new HashMap<>(); events = new ArrayList<>();
        when(groups.find("g")).thenReturn(group); when(groups.lock("g")).thenReturn(group);
        when(groups.isMember(eq("g"), anyInt())).thenAnswer(invocation -> invocation.<Integer>getArgument(1) <= 2 ? 1 : 0);
        when(groups.members("g")).thenReturn(List.of(new GroupOrderView.Member(1, "A", null), new GroupOrderView.Member(2, "B", null)));
        when(bills.latest("g")).thenAnswer(invocation -> latest);
        doAnswer(invocation -> { latest = invocation.getArgument(0); shares.put(latest.getId(), new ArrayList<>()); return null; }).when(bills).insert(any());
        doAnswer(invocation -> { GroupBillShare row = invocation.getArgument(0); shares.get(row.getBillId()).add(row); return null; }).when(bills).insertShare(any());
        when(bills.shares(anyString())).thenAnswer(invocation -> shares.get(invocation.getArgument(0)));
        when(bills.events("g")).thenAnswer(invocation -> events);
        doAnswer(invocation -> { events.add(invocation.getArgument(0)); return null; }).when(bills).insertEvent(any());
    }
    GroupBillRequest.Publish publication(int version) {
        return new GroupBillRequest.Publish(version, "meituan", new BigDecimal("44"), "8821",
                List.of(new GroupBillRequest.Item(1, "牛肉饭", new BigDecimal("30")), new GroupBillRequest.Item(2, "鸡肉饭", new BigDecimal("20"))),
                List.of(), new BigDecimal("10"), new BigDecimal("4"), "核对微信昵称后补款");
    }
    void allConfirmed() {
        service.publish("g", 1, publication(0));
        service.confirm("g", 1, new GroupBillRequest.Action(1, ""));
        service.confirm("g", 2, new GroupBillRequest.Action(1, ""));
    }
    @Test void completeReconciliationRequiresBothMembersAndOwnerReceipt() {
        allConfirmed();
        assertEquals("AWAITING_TRANSFER", latest.getStatus());
        assertThrows(IllegalArgumentException.class, () -> service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), true));
        service.transfer("g", 2, new GroupBillRequest.Action(1, "补款18元"));
        assertEquals("AWAITING_TRANSFER", latest.getStatus());
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, "已核对收款记录"), true);
        assertEquals("SETTLED", latest.getStatus());
        assertEquals(new BigDecimal("18.00"), shares.get(latest.getId()).get(1).getPayableAmount());
    }
    @Test void cannotRegisterTransferUntilEverybodyAgrees() {
        service.publish("g", 1, publication(0));
        service.confirm("g", 2, new GroupBillRequest.Action(1, ""));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("g", 2, new GroupBillRequest.Action(1, "")));
    }
    @Test void republishingInvalidatesOldConfirmationsAndRejectsStaleVersion() {
        service.publish("g", 1, publication(0));
        service.confirm("g", 2, new GroupBillRequest.Action(1, ""));
        service.publish("g", 1, publication(1));
        assertEquals(2, latest.getVersion());
        assertTrue(shares.get(latest.getId()).stream().allMatch(row -> row.getConfirmedAt() == null));
        assertThrows(IllegalArgumentException.class, () -> service.confirm("g", 2, new GroupBillRequest.Action(1, "")));
    }
    @Test void rejectsOtherUsersAndNonOwnerEdits() {
        assertThrows(IllegalArgumentException.class, () -> service.detail("g", 3));
        assertThrows(IllegalArgumentException.class, () -> service.publish("g", 2, publication(0)));
        allConfirmed();
        assertThrows(IllegalArgumentException.class, () -> service.transfer("g", 1, new GroupBillRequest.Action(1, "")));
        assertThrows(IllegalArgumentException.class, () -> service.receipt("g", 2, new GroupBillRequest.Receipt(1, 2, ""), true));
    }
    @Test void cannotRewriteBillAfterTransferEvenWhenReceiptWasRejected() {
        allConfirmed();
        service.transfer("g", 2, new GroupBillRequest.Action(1, ""));
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, "还没有核对到"), false);
        assertThrows(IllegalArgumentException.class, () -> service.publish("g", 1, publication(1)));
        assertNull(shares.get(latest.getId()).get(1).getTransferMarkedAt());
        assertTrue(events.stream().anyMatch(event -> event.getAction().equals("RECEIPT_REJECTED")));
    }
    @Test void repeatedActionsDoNotDuplicateRecords() {
        allConfirmed();
        int count = events.size();
        service.confirm("g", 2, new GroupBillRequest.Action(1, ""));
        assertEquals(count, events.size());
        service.transfer("g", 2, new GroupBillRequest.Action(1, ""));
        count = events.size();
        service.transfer("g", 2, new GroupBillRequest.Action(1, ""));
        assertEquals(count, events.size());
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), true);
        count = events.size();
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), true);
        assertEquals(count, events.size());
    }

    @Test void onlyOwnerCanFinishAfterEveryReceiptAndAnExplicitFinalClick() {
        allConfirmed();
        assertThrows(IllegalArgumentException.class, () -> service.complete("g", 1, new GroupBillRequest.Action(1, "")));
        service.transfer("g", 2, new GroupBillRequest.Action(1, ""));
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), true);
        assertEquals("SETTLED", latest.getStatus()); assertEquals("ORDERED", group.getStatus());
        assertThrows(IllegalArgumentException.class, () -> service.complete("g", 2, new GroupBillRequest.Action(1, "")));
        service.complete("g", 1, new GroupBillRequest.Action(1, "")); assertEquals("COMPLETED", group.getStatus());
        int count = events.size(); service.complete("g", 1, new GroupBillRequest.Action(1, "")); assertEquals(count, events.size());
    }
    @Test void openReportsBlockBillReplacementAndFinalCompletion() {
        allConfirmed(); when(reports.activeCount("g")).thenReturn(1);
        assertThrows(IllegalArgumentException.class, () -> service.publish("g", 1, publication(1)));
        service.transfer("g", 2, new GroupBillRequest.Action(1, ""));
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), true);
        assertThrows(IllegalArgumentException.class, () -> service.complete("g", 1, new GroupBillRequest.Action(1, "")));
        assertEquals("ORDERED", group.getStatus());
        when(reports.activeCount("g")).thenReturn(0); service.complete("g", 1, new GroupBillRequest.Action(1, ""));
        assertEquals("COMPLETED", group.getStatus());
    }
    @Test void completedGroupsCannotChangeBillOrPaymentRecords() {
        allConfirmed(); service.transfer("g", 2, new GroupBillRequest.Action(1, ""));
        service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), true); service.complete("g", 1, new GroupBillRequest.Action(1, ""));
        assertThrows(IllegalArgumentException.class, () -> service.dispute("g", 2, new GroupBillRequest.Action(1, "changed")));
        assertThrows(IllegalArgumentException.class, () -> service.publish("g", 1, publication(1)));
        assertThrows(IllegalArgumentException.class, () -> service.receipt("g", 1, new GroupBillRequest.Receipt(1, 2, ""), false));
        assertNotNull(service.detail("g", 2).bill());
    }
}
