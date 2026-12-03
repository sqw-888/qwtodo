package com.project.platform.service;

import com.project.platform.entity.GroupSelection;
import com.project.platform.vo.GroupBillView;
import java.util.*;
import java.util.stream.Collectors;

/** 只按明确同名关联；不同规格、不同参考单价或重复OCR行留给下单人核对。 */
public final class BillSelectionMatcher {
    private BillSelectionMatcher() {}
    public static GroupBillView.Recognition attach(GroupBillView.Recognition result, List<GroupSelection> selections) {
        Map<String, List<GroupSelection>> candidates = selections.stream().collect(Collectors.groupingBy(item -> key(item.getName())));
        Map<String, Long> counts = result.items().stream().collect(Collectors.groupingBy(item -> key(item.name()), Collectors.counting()));
        List<GroupBillView.AssignedItem> assigned = new ArrayList<>();
        int matched = 0;
        for (var line : result.items()) {
            List<GroupSelection> rows = candidates.getOrDefault(key(line.name()), List.of()).stream()
                    .sorted(Comparator.comparing(GroupSelection::getUserId).thenComparing(GroupSelection::getId)).toList();
            boolean oneOwner = rows.stream().map(GroupSelection::getUserId).distinct().count() == 1;
            boolean sameVariant = rows.stream().map(item -> key(item.getSpecification())).distinct().count() == 1
                    && rows.stream().map(item -> item.getUnitPrice().stripTrailingZeros()).distinct().count() == 1;
            if (rows.isEmpty() || counts.get(key(line.name())) != 1 || (!oneOwner && !sameVariant)) {
                assigned.add(new GroupBillView.AssignedItem(line.name(), line.amount(), null));
            } else {
                long[] weights = rows.stream().mapToLong(GroupSelection::getQuantity).toArray();
                long[] amounts = BillCalculator.allocate(BillCalculator.cents(line.amount(), "识别餐品金额"), weights);
                for (int i = 0; i < rows.size(); i++) {
                    var item = rows.get(i);
                    String label = item.getName() + (item.getSpecification().isBlank() ? "" : "（" + item.getSpecification() + "）");
                    assigned.add(new GroupBillView.AssignedItem(label.length() > 80 ? label.substring(0, 80) : label, BillCalculator.money(amounts[i]), item.getUserId()));
                }
                matched++;
            }
        }
        List<String> warnings = new ArrayList<>(result.warnings());
        if (!selections.isEmpty()) {
            warnings.removeIf(value -> value.startsWith("商品归属无法"));
            warnings.add("已依据共同清单关联" + matched + "种餐品；同款同规格同参考价的合并金额按所选数量分配，请核对实际份数和金额。");
            if (assigned.stream().anyMatch(item -> item.userId() == null)) warnings.add("部分餐品存在重名、规格差异或未匹配，请选择购买者；多人共有的一行可拆成多行分配。");
            if (matched < candidates.size()) warnings.add("共同清单中有餐品未与截图对应，请检查截图是否完整、餐品是否缺货或改名，必要时补充账单行。");
        }
        return new GroupBillView.Recognition(result.text(), result.actualAmount(), result.discountAmount(), result.deliveryFee(), result.packagingAmount(), result.items(), warnings, assigned);
    }
    private static String key(String value) { return value == null ? "" : value.replaceAll("[\\s（）()·]", "").toLowerCase(Locale.ROOT); }
}
