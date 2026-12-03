package com.project.platform.service;

import com.project.platform.dto.GroupReportRequest;
import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GroupReportServiceTest {
    GroupOrderMapper groups; GroupBillMapper bills; GroupReportMapper reports; GroupReportService service;
    GroupOrder group; GroupBill bill; GroupBillShare owner, target; GroupReport stored; List<GroupReportEvent> history;
    @BeforeEach void setup() {
        groups = mock(GroupOrderMapper.class); bills = mock(GroupBillMapper.class); reports = mock(GroupReportMapper.class);
        service = new GroupReportService(groups, bills, reports); history = new ArrayList<>();
        group = new GroupOrder(); group.setId("g"); group.setOwnerId(1); group.setShopName("test"); group.setStatus("ORDERED");
        bill = new GroupBill(); bill.setId("bill"); bill.setVersion(1);
        owner = new GroupBillShare(); owner.setUserId(1); owner.setDisplayName("A"); owner.setPayableAmount(new BigDecimal("26"));
        target = new GroupBillShare(); target.setUserId(2); target.setDisplayName("B"); target.setPayableAmount(new BigDecimal("18"));
        when(groups.find("g")).thenReturn(group); when(groups.lock("g")).thenReturn(group);
        when(groups.isMember(eq("g"), anyInt())).thenAnswer(inv -> inv.<Integer>getArgument(1) <= 3 ? 1 : 0);
        when(bills.latest("g")).thenReturn(bill); when(bills.shares("bill")).thenReturn(List.of(owner, target));
        doAnswer(inv -> { stored = inv.getArgument(0); return null; }).when(reports).insert(any());
        when(reports.find(anyString())).thenAnswer(inv -> stored != null && stored.getId().equals(inv.getArgument(0)) ? stored : null);
        when(reports.activeTarget("bill", 2)).thenAnswer(inv -> stored != null && List.of("PENDING", "PROCESSING").contains(stored.getStatus()) ? stored : null);
        doAnswer(inv -> { GroupReport row = inv.getArgument(0); row.setVersion(row.getVersion() + 1); return null; }).when(reports).update(any());
        doAnswer(inv -> { history.add(inv.getArgument(0)); return null; }).when(reports).insertEvent(any());
        when(reports.events(anyString())).thenReturn(history);
    }
    GroupReport create() { return service.create("g", 1, new GroupReportRequest.Create(1, 2, "尚未收到，请协助核对")).report(); }
    Admin admin() { Admin admin = new Admin(); admin.setId(8); admin.setNickname("平台客服"); return admin; }
    @Test void ownerCanReportUnreceivedShareAndRepeatDoesNotDuplicate() {
        GroupReport report = create(); assertEquals(new BigDecimal("18"), report.getAmount()); assertEquals("PENDING", report.getStatus());
        assertEquals(report.getId(), create().getId()); verify(reports, times(1)).insert(any()); assertEquals(1, history.size());
    }
    @Test void rejectsNonOwnerUnrelatedMemberAndAlreadyReceivedShare() {
        assertThrows(IllegalArgumentException.class, () -> service.create("g", 2, new GroupReportRequest.Create(1, 1, "text")));
        assertThrows(IllegalArgumentException.class, () -> service.create("g", 1, new GroupReportRequest.Create(1, 3, "text")));
        target.setReceivedAt(java.time.LocalDateTime.now()); assertThrows(IllegalArgumentException.class, this::create);
    }
    @Test void rejectsOldBillAndClosedGroup() {
        assertThrows(IllegalArgumentException.class, () -> service.create("g", 1, new GroupReportRequest.Create(2, 2, "text")));
        group.setStatus("COMPLETED"); assertThrows(IllegalArgumentException.class, this::create);
    }
    @Test void targetCanExplainButCannotWithdrawAndOthersCannotParticipate() {
        GroupReport report = create();
        service.memberAction("g", report.getId(), 2, new GroupReportRequest.Action(1, "我已转账，请核对收款账号"), false);
        assertEquals(2, history.size());
        assertThrows(IllegalArgumentException.class, () -> service.memberAction("g", report.getId(), 2, new GroupReportRequest.Action(2, "withdraw"), true));
        assertThrows(IllegalArgumentException.class, () -> service.memberAction("g", report.getId(), 3, new GroupReportRequest.Action(2, "text"), false));
    }
    @Test void adminMustAcceptBeforeResolutionAndCannotSilentlyRewriteFinalResult() {
        GroupReport report = create();
        assertThrows(IllegalArgumentException.class, () -> service.review(report.getId(), admin(), new GroupReportRequest.Review(1, "RESOLVED", "result")));
        service.review(report.getId(), admin(), new GroupReportRequest.Review(1, "PROCESSING", "已受理，请双方补充说明"));
        assertEquals("PROCESSING", stored.getStatus());
        assertThrows(IllegalArgumentException.class, () -> service.review(report.getId(), admin(), new GroupReportRequest.Review(1, "RESOLVED", "stale")));
        service.review(report.getId(), admin(), new GroupReportRequest.Review(2, "RESOLVED", "双方核对后已解决"));
        assertEquals("双方核对后已解决", stored.getResolution()); assertEquals(3, history.size());
        assertThrows(IllegalArgumentException.class, () -> service.review(report.getId(), admin(), new GroupReportRequest.Review(3, "REJECTED", "changed")));
    }
    @Test void ownerCanWithdrawWithReasonAndAuditIsRetained() {
        GroupReport report = create(); service.memberAction("g", report.getId(), 1, new GroupReportRequest.Action(1, "已核对收到，撤回"), true);
        assertEquals("WITHDRAWN", stored.getStatus()); assertEquals(2, history.size());
        assertThrows(IllegalArgumentException.class, () -> service.memberAction("g", report.getId(), 1, new GroupReportRequest.Action(2, "again"), false));
    }
}
