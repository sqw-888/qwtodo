package com.project.platform.service;

import com.project.platform.entity.GroupSelection;
import com.project.platform.vo.GroupBillView;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class BillSelectionMatcherTest {
    GroupSelection item(String id, int user, String name, String spec, int quantity, String price) {
        var row = new GroupSelection(); row.setId(id); row.setUserId(user); row.setName(name); row.setSpecification(spec); row.setQuantity(quantity); row.setUnitPrice(new BigDecimal(price)); return row;
    }
    GroupBillView.Recognition receipt(String text) { return BillTextParser.parse(text); }
    @Test void sharedSameVariantSplitsActualLineByQuantityWithExactCentTotal() {
        var result = BillSelectionMatcher.attach(receipt("牛肉饭 ￥60.01\n实付 ￥60.01"), List.of(
                item("a", 1, "牛肉饭", "微辣", 1, "20"), item("b", 2, "牛肉饭", "微辣", 2, "20.00")));
        assertEquals(2, result.assignedItems().size());
        assertEquals(new BigDecimal("20.00"), result.assignedItems().get(0).amount());
        assertEquals(new BigDecimal("40.01"), result.assignedItems().get(1).amount());
        assertEquals(2, result.assignedItems().get(1).userId());
    }
    @Test void differentVariantsOrReferencePricesRemainUnassigned() {
        for (var other : List.of(item("b", 2, "牛肉饭", "大份", 1, "20"), item("b", 2, "牛肉饭", "微辣", 1, "25"))) {
            var result = BillSelectionMatcher.attach(receipt("牛肉饭 ￥40.00"), List.of(item("a", 1, "牛肉饭", "微辣", 1, "20"), other));
            assertEquals(1, result.assignedItems().size()); assertNull(result.assignedItems().get(0).userId());
        }
    }
    @Test void duplicateRecognizedNamesAreNotAssignedTwice() {
        var result = BillSelectionMatcher.attach(receipt("牛肉饭 ￥20.00\n牛肉饭 ￥20.00"), List.of(item("a", 1, "牛肉饭", "", 1, "20")));
        assertEquals(2, result.assignedItems().size()); assertTrue(result.assignedItems().stream().allMatch(row -> row.userId() == null));
    }
    @Test void unknownFoodRemainsVisibleAndUnassigned() {
        var result = BillSelectionMatcher.attach(receipt("牛肉饭 ￥20.00\n鸡肉饭 ￥10.00"), List.of(item("a", 1, "牛肉饭", "", 1, "20")));
        assertEquals(1, result.assignedItems().get(0).userId()); assertNull(result.assignedItems().get(1).userId());
        assertTrue(result.warnings().stream().anyMatch(value -> value.contains("未匹配")));
    }
}
