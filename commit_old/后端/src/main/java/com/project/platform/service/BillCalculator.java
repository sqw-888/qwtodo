package com.project.platform.service;

import com.project.platform.dto.GroupBillRequest;
import com.project.platform.entity.GroupBillShare;
import com.project.platform.vo.GroupOrderView;
import java.math.BigDecimal;
import java.util.*;

/** 以分为单位计算，最大余数法分配尾差，确保所有人的金额之和严格等于整单实付。 */
public final class BillCalculator {
    private BillCalculator() {}

    public static List<GroupBillShare> calculate(List<GroupOrderView.Member> members, GroupBillRequest.Publish request) {
        Map<Integer, GroupBillShare> shares = new TreeMap<>();
        for (var member : members) {
            GroupBillShare row = new GroupBillShare();
            row.setUserId(member.userId()); row.setDisplayName(member.displayName());
            row.setItemsText(""); row.setFoodAmount(BigDecimal.ZERO); row.setPackagingAmount(BigDecimal.ZERO);
            shares.put(member.userId(), row);
        }
        if (request.items() == null || request.items().isEmpty()) throw new IllegalArgumentException("请先识别或补充餐品，并分配给成员");
        for (var item : request.items()) {
            if (item == null || item.userId() == null || !shares.containsKey(item.userId())) throw new IllegalArgumentException("每份餐品都需分配给本拼单成员");
            if (item.name() == null || item.name().isBlank() || item.name().length() > 80) throw new IllegalArgumentException("餐品名称需为1至80字");
            var row = shares.get(item.userId());
            var amount = money(cents(item.amount(), "餐品金额"));
            row.setFoodAmount(row.getFoodAmount().add(amount));
            row.setItemsText(row.getItemsText() + item.name().trim().replaceAll("[\\r\\n]+", " ") + " ¥" + amount + "\n");
        }
        Set<Integer> packaged = new HashSet<>();
        if (request.packaging() != null) for (var fee : request.packaging()) {
            if (fee == null || fee.userId() == null || !shares.containsKey(fee.userId()) || !packaged.add(fee.userId())) throw new IllegalArgumentException("包装费成员无效或重复");
            shares.get(fee.userId()).setPackagingAmount(money(cents(fee.amount(), "包装费")));
        }
        List<GroupBillShare> rows = new ArrayList<>(shares.values());
        long[] weights = rows.stream().mapToLong(row -> cents(row.getFoodAmount(), "餐品小计")).toArray();
        long food = Arrays.stream(weights).sum();
        long packaging = rows.stream().mapToLong(row -> cents(row.getPackagingAmount(), "包装费")).sum();
        long discount = cents(request.discountAmount(), "共同优惠");
        long delivery = cents(request.deliveryFee(), "配送费");
        long actual = cents(request.actualAmount(), "实付金额");
        if (food == 0 || discount > food) throw new IllegalArgumentException("餐品小计须大于0，共同优惠不能超过餐品小计");
        if (actual <= 0 || food + packaging - discount + delivery != actual) throw new IllegalArgumentException("餐品加包装费、减共同优惠、加配送费，必须等于整单实付，请修改识别结果");
        long[] discounts = allocate(discount, weights);
        long[] equal = new long[rows.size()]; Arrays.fill(equal, 1);
        long[] deliveries = allocate(delivery, equal);
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            row.setDiscountShare(money(discounts[i])); row.setDeliveryShare(money(deliveries[i]));
            row.setPayableAmount(money(weights[i] + cents(row.getPackagingAmount(), "包装费") - discounts[i] + deliveries[i]));
        }
        return rows;
    }

    static long[] allocate(long total, long[] weights) {
        long sum = Arrays.stream(weights).sum();
        long[] result = new long[weights.length];
        if (total == 0) return result;
        if (sum == 0) throw new IllegalArgumentException("分摊基数不能为0");
        List<Integer> indexes = new ArrayList<>();
        long assigned = 0;
        for (int i = 0; i < weights.length; i++) {
            result[i] = total * weights[i] / sum; assigned += result[i]; indexes.add(i);
        }
        indexes.sort(Comparator.<Integer>comparingLong(i -> total * weights[i] % sum).reversed().thenComparingInt(i -> i));
        for (int i = 0; i < total - assigned; i++) result[indexes.get(i)]++;
        return result;
    }

    public static long cents(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.compareTo(new BigDecimal("9999.99")) > 0 || value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(label + "需为0至9999.99元，最多两位小数");
        }
        return value.movePointRight(2).longValueExact();
    }

    public static BigDecimal money(long cents) { return BigDecimal.valueOf(cents, 2); }
}
