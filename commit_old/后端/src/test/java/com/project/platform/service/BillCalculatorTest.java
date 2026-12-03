package com.project.platform.service;

import com.project.platform.dto.GroupBillRequest;
import com.project.platform.vo.GroupOrderView;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BillCalculatorTest {
    private final List<GroupOrderView.Member> members = List.of(new GroupOrderView.Member(1, "A", null), new GroupOrderView.Member(2, "B", null));
    private GroupBillRequest.Publish request(String a, String b, String discount, String delivery, String actual) {
        return new GroupBillRequest.Publish(0, "meituan", new BigDecimal(actual), "",
                List.of(new GroupBillRequest.Item(1, "A的餐", new BigDecimal(a)), new GroupBillRequest.Item(2, "B的餐", new BigDecimal(b))),
                List.of(), new BigDecimal(discount), new BigDecimal(delivery), "");
    }
    @Test void dividesDiscountByFoodAndDeliveryEqually() {
        var rows = BillCalculator.calculate(members, request("30", "20", "10", "4", "44"));
        assertEquals(new BigDecimal("26.00"), rows.get(0).getPayableAmount());
        assertEquals(new BigDecimal("18.00"), rows.get(1).getPayableAmount());
    }
    @Test void allRoundingRemaindersAreConserved() {
        for (int count = 2; count < 15; count++) {
            List<GroupOrderView.Member> people = new ArrayList<>();
            List<GroupBillRequest.Item> items = new ArrayList<>();
            for (int i = 0; i < count; i++) { people.add(new GroupOrderView.Member(i, "同学" + i, null)); items.add(new GroupBillRequest.Item(i, "饭", new BigDecimal("3.33"))); }
            BigDecimal actual = new BigDecimal("3.33").multiply(BigDecimal.valueOf(count)).subtract(new BigDecimal("1.00")).add(new BigDecimal("1.01"));
            var rows = BillCalculator.calculate(people, new GroupBillRequest.Publish(0, "taobao", actual, "", items, List.of(), new BigDecimal("1.00"), new BigDecimal("1.01"), ""));
            assertEquals(0, actual.compareTo(rows.stream().map(row -> row.getPayableAmount()).reduce(BigDecimal.ZERO, BigDecimal::add)));
            assertEquals(new BigDecimal("1.00"), rows.stream().map(row -> row.getDiscountShare()).reduce(BigDecimal.ZERO, BigDecimal::add));
            assertEquals(new BigDecimal("1.01"), rows.stream().map(row -> row.getDeliveryShare()).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
    }
    @Test void rejectsMismatchedTotalAndImpossibleDiscount() {
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(members, request("30", "20", "10", "4", "43")));
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(members, request("3", "2", "10", "4", "1")));
    }
    @Test void rejectsUnassignedItemsAndFractionalCents() {
        var input = request("30", "20", "10", "4", "44");
        var bad = new GroupBillRequest.Publish(0, "meituan", input.actualAmount(), "", List.of(new GroupBillRequest.Item(null, "饭", new BigDecimal("44"))), List.of(), BigDecimal.ZERO, BigDecimal.ZERO, "");
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(members, bad));
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.cents(new BigDecimal("1.001"), "金额"));
    }
}
