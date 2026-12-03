package com.project.platform.vo;

import com.project.platform.entity.*;
import java.util.List;

public final class GroupReportView {
    private GroupReportView() {}
    public record Detail(GroupReport report, List<GroupReportEvent> events, List<GroupBillShare> billShares) {}
}
