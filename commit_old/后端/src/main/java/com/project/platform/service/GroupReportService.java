package com.project.platform.service;

import com.project.platform.dto.GroupReportRequest;
import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import com.project.platform.vo.GroupReportView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class GroupReportService {
    private final GroupOrderMapper groups;
    private final GroupBillMapper bills;
    private final GroupReportMapper reports;
    public GroupReportService(GroupOrderMapper groups, GroupBillMapper bills, GroupReportMapper reports) { this.groups = groups; this.bills = bills; this.reports = reports; }

    public List<GroupReportView.Detail> memberList(String id, Integer userId) {
        requireMember(id, userId);
        return reports.memberList(id, userId).stream().map(this::detail).toList();
    }
    public List<GroupReport> adminList(String status) {
        if (status != null && !status.isBlank() && !List.of("PENDING", "PROCESSING", "RESOLVED", "REJECTED", "WITHDRAWN").contains(status)) throw new IllegalArgumentException("举报筛选状态无效");
        return reports.adminList(status);
    }
    public GroupReportView.Detail adminDetail(String id) { return detail(requireReport(id)); }

    @Transactional
    public GroupReportView.Detail create(String id, Integer userId, GroupReportRequest.Create request) {
        GroupOrder group = groups.lock(id); requireMember(id, userId);
        if (!group.getOwnerId().equals(userId)) throw new IllegalArgumentException("仅发起人可以提交未收到补款的举报");
        if (!"ORDERED".equals(group.getStatus())) throw new IllegalArgumentException("请在账单发布后、拼单结束前提交举报");
        GroupBill bill = bills.latest(id);
        if (bill == null || !Objects.equals(request.billVersion(), bill.getVersion())) throw new IllegalArgumentException("账单已变化，请刷新后重新核对");
        var rows = bills.shares(bill.getId());
        GroupBillShare target = rows.stream().filter(row -> Objects.equals(row.getUserId(), request.targetId())).findFirst().orElseThrow(() -> new IllegalArgumentException("被举报成员不在本版账单中"));
        if (userId.equals(target.getUserId()) || target.getPayableAmount().signum() <= 0 || target.getReceivedAt() != null) throw new IllegalArgumentException("只能举报尚未核对收到的成员补款");
        String reason = note(request.reason());
        GroupReport existing = reports.activeTarget(bill.getId(), target.getUserId());
        if (existing != null) return detail(existing);
        GroupReport report = new GroupReport();
        report.setId(UUID.randomUUID().toString()); report.setGroupId(id); report.setShopName(group.getShopName());
        report.setBillId(bill.getId()); report.setBillVersion(bill.getVersion()); report.setReporterId(userId);
        report.setReporterName(rows.stream().filter(row -> row.getUserId().equals(userId)).findFirst().orElseThrow().getDisplayName());
        report.setTargetId(target.getUserId()); report.setTargetName(target.getDisplayName()); report.setAmount(target.getPayableAmount());
        report.setReason(reason); report.setStatus("PENDING"); report.setVersion(1);
        reports.insert(report); event(report, userId, report.getReporterName(), "USER", "SUBMITTED", "发起人反映未收到补款。" + reason);
        return detail(requireReport(report.getId()));
    }

    @Transactional
    public GroupReportView.Detail memberAction(String groupId, String id, Integer userId, GroupReportRequest.Action request, boolean withdraw) {
        groups.lock(groupId); requireMember(groupId, userId);
        GroupReport report = requireReport(id);
        if (!report.getGroupId().equals(groupId) || (!report.getReporterId().equals(userId) && !report.getTargetId().equals(userId))) throw new IllegalArgumentException("仅举报双方可以查看和补充说明");
        current(report, request.version());
        if (!open(report)) throw new IllegalArgumentException("该举报已结束，不能继续操作");
        String message = note(request.note());
        if (withdraw && !report.getReporterId().equals(userId)) throw new IllegalArgumentException("仅举报发起人可以撤回");
        if (withdraw) report.setStatus("WITHDRAWN");
        reports.update(report);
        event(report, userId, report.getReporterId().equals(userId) ? report.getReporterName() : report.getTargetName(), "USER", withdraw ? "WITHDRAWN" : "STATEMENT", message);
        return detail(requireReport(report.getId()));
    }

    @Transactional
    public GroupReportView.Detail review(String id, Admin admin, GroupReportRequest.Review request) {
        GroupReport first = requireReport(id); groups.lock(first.getGroupId());
        GroupReport report = requireReport(id); current(report, request.version());
        String target = request.status();
        boolean accepting = "PENDING".equals(report.getStatus()) && "PROCESSING".equals(target);
        boolean deciding = "PROCESSING".equals(report.getStatus()) && List.of("RESOLVED", "REJECTED").contains(target == null ? "" : target);
        if (!accepting && !deciding) throw new IllegalArgumentException("请先受理待处理举报，再填写处理结果；已结束举报不能重复处理");
        String message = note(request.note());
        report.setStatus(target); report.setOperatorId(admin.getId());
        report.setOperatorName(admin.getNickname() == null || admin.getNickname().isBlank() ? admin.getUsername() : admin.getNickname());
        if (deciding) report.setResolution(message);
        reports.update(report); event(report, admin.getId(), report.getOperatorName(), "ADMIN", target, message);
        return detail(requireReport(report.getId()));
    }
    private GroupReportView.Detail detail(GroupReport report) { return new GroupReportView.Detail(report, reports.events(report.getId()), bills.shares(report.getBillId())); }
    private GroupReport requireReport(String id) { GroupReport report = reports.find(id); if (report == null) throw new IllegalArgumentException("举报记录不存在"); return report; }
    private void requireMember(String id, Integer userId) { if (groups.find(id) == null || groups.isMember(id, userId) == 0) throw new IllegalArgumentException("仅本单成员可以查看相关举报"); }
    private void current(GroupReport report, Integer version) { if (!Objects.equals(report.getVersion(), version)) throw new IllegalArgumentException("举报已有新进展，请刷新后重试"); }
    private boolean open(GroupReport report) { return List.of("PENDING", "PROCESSING").contains(report.getStatus()); }
    private String note(String value) { String note = value == null ? "" : value.trim(); if (note.isBlank() || note.length() > 1000) throw new IllegalArgumentException("请填写1至1000字的问题说明或处理意见"); return note; }
    private void event(GroupReport report, Integer actor, String name, String role, String action, String note) {
        GroupReportEvent event = new GroupReportEvent(); event.setReportId(report.getId()); event.setActorId(actor); event.setActorName(name);
        event.setActorRole(role); event.setAction(action); event.setNote(note); reports.insertEvent(event);
    }
}
