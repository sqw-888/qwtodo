package com.project.platform.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class BillTextParserTest {
    @Test void extractsReceiptInsteadOfTreatingOrderNumberAsMoney() {
        var result = BillTextParser.parse("订单号 202612010044\n牛肉饭 ×1 ￥30.00\n鸡肉饭 ×1 ￥20.00\n满减优惠 -10.00\n配送费 ￥4.00\n包装费 ￥0.00\n实付 ￥44.00");
        assertEquals(new BigDecimal("44.00"), result.actualAmount());
        assertEquals(new BigDecimal("10.00"), result.discountAmount());
        assertEquals(2, result.items().size());
        assertEquals("牛肉饭", result.items().get(0).name());
    }
    @Test void aggregateDiscountDoesNotDoubleCountItsParts() {
        var result = BillTextParser.parse("店铺优惠 -8.00\n红包 -2.00\n优惠合计 ￥10.00\n实付 ￥44.00");
        assertEquals(new BigDecimal("10.00"), result.discountAmount());
    }
    @Test void missingFieldsStayMissingAndTotalIsNotClaimedAsPaid() {
        var result = BillTextParser.parse("合计 ￥50.00\n订单编号 123456789012345");
        assertNull(result.actualAmount());
        assertNull(result.deliveryFee());
        assertTrue(result.items().isEmpty());
        assertFalse(result.warnings().isEmpty());
    }
    @Test void handlesSpacedChineseAndDoesNotConfuseSavingsWithPaidAmount() {
        var result = BillTextParser.parse("牛 肉 饭 # 30.00\n实 付 #44.00 共优惠10.00");
        assertEquals("牛肉饭", result.items().get(0).name());
        assertEquals(new BigDecimal("44.00"), result.actualAmount());
    }
}
