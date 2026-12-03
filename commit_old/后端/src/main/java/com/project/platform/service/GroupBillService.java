package com.project.platform.service;

import com.project.platform.dto.GroupBillRequest;
import com.project.platform.entity.*;
import com.project.platform.mapper.*;
import com.project.platform.vo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class GroupBillService {
    private final GroupOrderMapper groups;
    private final GroupBillMapper bills;
    private final GroupReportMapper reports;
    public GroupBillService(GroupOrderMapper groups, GroupBillMapper bills, GroupReportMapper reports) { this.groups = groups; this.bills = bills; this.reports = reports; }

    public GroupBillView.Detail detail(String id, Integer userId) {
        requireMember(id, userId);
        GroupBill bill = bills.latest(id);
        return new GroupBillView.Detail(bill, bill == null ? List.of() : bills.shares(bill.getId()), bills.events(id));
    }

    public void requireRecognizeAccess(String id, Integer userId) {
        GroupOrder group = requireMember(id, userId);
        if (!group.getOwnerId().equals(userId)) throw new IllegalArgumentException("仅下单人可以识别订单截图");
        if (!List.of("READY", "ORDERED").contains(group.getStatus())) throw new IllegalArgumentException("请先确认拼单成员再上传订单截图");
    }

    @Transactional
    public GroupBillView.Detail publish(String id, Integer userId, GroupBillRequest.Publish request) {
        GroupOrder group = locked(id, userId);
        if (!group.getOwnerId().equals(userId)) throw new IllegalArgumentException("仅下单人可以发布分摊账单");
        if (!List.of("READY", "ORDERED").contains(group.getStatus())) throw new IllegalArgumentException("请先确认拼单成员");
        if (reports.activeCount(id) > 0) throw new IllegalArgumentException("存在待处理举报，请先处理争议后再修改账单");
        GroupBill previous = bills.latest(id);
        int version = previous == null ? 0 : previous.getVersion();
        if (!Objects.equals(request.expectedVersion(), version)) throw new IllegalArgumentException("账单已更新，请刷新后重新编辑");
        if (previous != null && Boolean.TRUE.equals(previous.getReconciliationStarted())) throw new IllegalArgumentException("已有补款登记，不能重新发布金额；请先处理实际款项争议");
        if (!List.of("meituan", "taobao").contains(request.platform() == null ? "" : request.platform())) throw new IllegalArgumentException("请选择实际下单平台");
        List<GroupBillShare> shares = BillCalculator.calculate(groups.members(id), request);
        if (previous != null) { previous.setStatus("SUPERSEDED"); bills.update(previous); }
        GroupBill bill = new GroupBill();
        bill.setId(UUID.randomUUID().toString()); bill.setGroupId(id); bill.setVersion(version + 1);
        bill.setStatus("PENDING_CONFIRMATION"); bill.setReconciliationStarted(false);
        bill.setActualAmount(request.actualAmount()); bill.setDiscountAmount(request.discountAmount()); bill.setDeliveryFee(request.deliveryFee());
        bill.setReceivingInstructions(text(request.receivingInstructions(), 300));
        bills.insert(bill);
        for (var share : shares) { share.setBillId(bill.getId()); bills.insertShare(share); }
        group.setStatus("ORDERED"); group.setOrderedPlatform(request.platform()); group.setActualAmount(request.actualAmount());
        group.setOrderTail(text(request.orderTail(), 32)); groups.update(group);
        event(bill, userId, null, "PUBLISHED", "发布分摊账单，整单实付 ¥" + request.actualAmount() + "；所有成员需确认本版金额");
        return detail(id, userId);
    }

    @Transactional
    public GroupBillView.Detail confirm(String id, Integer userId, GroupBillRequest.Action request) {
        GroupOrder group = locked(id, userId);
        GroupBill bill = current(id, request.version());
        GroupBillShare share = own(bill, userId);
        if (share.getConfirmedAt() != null) return detail(id, userId);
        if (Boolean.TRUE.equals(bill.getReconciliationStarted())) throw new IllegalArgumentException("账单已进入补款阶段，不能更改金额确认");
        share.setConfirmedAt(LocalDateTime.now()); share.setDisputeNote(null); bills.updateShare(share);
        event(bill, userId, userId, "AMOUNT_CONFIRMED", "确认自己承担 ¥" + share.getPayableAmount());
        refreshStatus(group, bill);
        return detail(id, userId);
    }

    @Transactional
    public GroupBillView.Detail dispute(String id, Integer userId, GroupBillRequest.Action request) {
        locked(id, userId);
        GroupBill bill = current(id, request.version());
        if (Boolean.TRUE.equals(bill.getReconciliationStarted())) throw new IllegalArgumentException("已有补款登记，不能修改金额确认，请联系下单人核对款项");
        String reason = text(request.note(), 300);
        if (reason.isBlank()) throw new IllegalArgumentException("请说明需要修改的金额或餐品");
        GroupBillShare share = own(bill, userId);
        share.setDisputeNote(reason); share.setConfirmedAt(null); bills.updateShare(share);
        bill.setStatus("PENDING_CONFIRMATION"); bills.update(bill);
        event(bill, userId, userId, "AMOUNT_DISPUTED", reason);
        return detail(id, userId);
    }

    @Transactional
    public GroupBillView.Detail transfer(String id, Integer userId, GroupBillRequest.Action request) {
        GroupOrder group = locked(id, userId);
        GroupBill bill = current(id, request.version());
        GroupBillShare share = own(bill, userId);
        if (group.getOwnerId().equals(userId) || share.getPayableAmount().signum() == 0) throw new IllegalArgumentException("你无需向下单人补款");
        if (share.getTransferMarkedAt() != null) return detail(id, userId);
        if (!"AWAITING_TRANSFER".equals(bill.getStatus())) throw new IllegalArgumentException("请先等待所有成员确认金额");
        share.setTransferMarkedAt(LocalDateTime.now()); share.setTransferNote(text(request.note(), 300)); bills.updateShare(share);
        bill.setReconciliationStarted(true); bills.update(bill);
        event(bill, userId, group.getOwnerId(), "TRANSFER_RECORDED", "登记向下单人补款 ¥" + share.getPayableAmount() + "。" + share.getTransferNote());
        return detail(id, userId);
    }

    @Transactional
    public GroupBillView.Detail receipt(String id, Integer userId, GroupBillRequest.Receipt request, boolean received) {
        GroupOrder group = locked(id, userId);
        if (!group.getOwnerId().equals(userId)) throw new IllegalArgumentException("仅下单人可以核对收款");
        GroupBill bill = current(id, request.version());
        GroupBillShare share = own(bill, request.userId());
        if (Objects.equals(userId, request.userId()) || share.getPayableAmount().signum() == 0) throw new IllegalArgumentException("该成员无需补款");
        if (received && share.getReceivedAt() != null) return detail(id, userId);
        if (share.getReceivedAt() != null) throw new IllegalArgumentException("该笔款项已完成收款核对");
        if (share.getTransferMarkedAt() == null) throw new IllegalArgumentException("该成员尚未登记补款");
        String note = text(request.note(), 300);
        if (received) share.setReceivedAt(LocalDateTime.now());
        else {
            if (note.isBlank()) throw new IllegalArgumentException("请填写未收到款项的说明");
            share.setTransferMarkedAt(null); share.setTransferNote(null);
        }
        bills.updateShare(share);
        event(bill, userId, request.userId(), received ? "RECEIPT_CONFIRMED" : "RECEIPT_REJECTED",
                (received ? "核对收到 " : "未核对到 ") + share.getDisplayName() + " 的 ¥" + share.getPayableAmount() + "。" + note);
        refreshStatus(group, bill);
        return detail(id, userId);
    }

    private void refreshStatus(GroupOrder group, GroupBill bill) {
        List<GroupBillShare> rows = bills.shares(bill.getId());
        if (rows.stream().anyMatch(row -> row.getConfirmedAt() == null)) bill.setStatus("PENDING_CONFIRMATION");
        else if (rows.stream().filter(row -> !row.getUserId().equals(group.getOwnerId()) && row.getPayableAmount().signum() > 0)
                .allMatch(row -> row.getReceivedAt() != null)) bill.setStatus("SETTLED");
        else bill.setStatus("AWAITING_TRANSFER");
        bills.update(bill);
    }

    @Transactional
    public GroupBillView.Detail complete(String id, Integer userId, GroupBillRequest.Action request) {
        GroupOrder group = groups.lock(id);
        if (group == null || !group.getOwnerId().equals(userId) || groups.isMember(id, userId) == 0) throw new IllegalArgumentException("仅发起人可以最终结束拼单");
        GroupBill bill = current(id, request.version());
        if ("COMPLETED".equals(group.getStatus())) return detail(id, userId);
        var rows = bills.shares(bill.getId());
        if (!"ORDERED".equals(group.getStatus()) || !"SETTLED".equals(bill.getStatus()) || rows.stream().anyMatch(row -> row.getConfirmedAt() == null)
                || rows.stream().anyMatch(row -> !row.getUserId().equals(userId) && row.getPayableAmount().signum() > 0 && row.getReceivedAt() == null)) {
            throw new IllegalArgumentException("请先等待成员确认金额，并逐笔核对收到所有应收补款");
        }
        if (reports.activeCount(id) > 0) throw new IllegalArgumentException("还有举报待处理，请先处理或撤回已经解决的举报");
        group.setStatus("COMPLETED"); groups.update(group);
        event(bill, userId, null, "GROUP_COMPLETED", "发起人确认补款已核对完毕，结束本次拼单");
        return detail(id, userId);
    }

    private GroupOrder requireMember(String id, Integer userId) {
        GroupOrder group = groups.find(id);
        if (group == null || groups.isMember(id, userId) == 0) throw new IllegalArgumentException("仅拼单成员可以查看账单");
        return group;
    }
    private GroupOrder locked(String id, Integer userId) {
        GroupOrder group = groups.lock(id);
        if (group == null || groups.isMember(id, userId) == 0) throw new IllegalArgumentException("仅拼单成员可以操作账单");
        if ("COMPLETED".equals(group.getStatus())) throw new IllegalArgumentException("拼单已结束，账单与对账记录只读");
        return group;
    }
    private GroupBill current(String id, Integer version) {
        GroupBill bill = bills.latest(id);
        if (bill == null || !Objects.equals(bill.getVersion(), version)) throw new IllegalArgumentException("账单版本已变化，请刷新后核对最新金额");
        return bill;
    }
    private GroupBillShare own(GroupBill bill, Integer userId) {
        return bills.shares(bill.getId()).stream().filter(row -> row.getUserId().equals(userId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("账单成员不存在"));
    }
    private void event(GroupBill bill, Integer actor, Integer target, String action, String note) {
        GroupBillEvent event = new GroupBillEvent();
        event.setBillId(bill.getId()); event.setBillVersion(bill.getVersion()); event.setActorId(actor); event.setTargetId(target);
        event.setActorName(own(bill, actor).getDisplayName()); event.setAction(action); event.setNote(note); bills.insertEvent(event);
    }
    private String text(String value, int max) {
        String result = value == null ? "" : value.trim();
        if (result.length() > max) throw new IllegalArgumentException("填写内容超过" + max + "字");
        return result;
    }
}
