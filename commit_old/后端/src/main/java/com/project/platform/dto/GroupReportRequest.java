package com.project.platform.dto;

public final class GroupReportRequest {
    private GroupReportRequest() {}
    public record Create(Integer billVersion, Integer targetId, String reason) {}
    public record Action(Integer version, String note) {}
    public record Review(Integer version, String status, String note) {}
}
