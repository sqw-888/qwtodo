package com.project.platform.dto;

import java.math.BigDecimal;

public final class GroupSelectionRequest {
    private GroupSelectionRequest() {}
    public record Item(String name, String specification, BigDecimal quantity, BigDecimal unitPrice, Integer version) {}
}
