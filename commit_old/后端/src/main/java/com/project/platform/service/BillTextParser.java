package com.project.platform.service;

import com.project.platform.vo.GroupBillView;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** OCR结果只作可编辑建议，不将未识别字段替换成虚构金额。 */
public final class BillTextParser {
    private static final Pattern MONEY = Pattern.compile("[-−]?\\s*[¥￥]?\\s*(\\d{1,5}(?:[.．]\\d{1,2})?)(?:元)?");
    private static final Pattern ITEM = Pattern.compile("^(.+?)\\s*[¥￥]\\s*(\\d{1,5}(?:\\.\\d{1,2})?)\\s*(?:元)?$");
    private static final Pattern ITEM_DECIMAL = Pattern.compile("^(.+?)\\s+(\\d{1,5}\\.\\d{1,2})\\s*(?:元)?$");
    private static final Pattern PAID = Pattern.compile("(?:实付(?:款)?|实际支付|支付金额|已付款|已支付|付款金额|实收)\\s*[:：]?\\s*[^\\d\\r\\n]{0,4}(\\d{1,5}(?:\\.\\d{1,2})?)");
    private BillTextParser() {}

    public static GroupBillView.Recognition parse(String text) {
        BigDecimal actual = null, discountTotal = null, discountParts = BigDecimal.ZERO;
        BigDecimal delivery = null, packaging = null;
        List<GroupBillView.OcrItem> items = new ArrayList<>();
        String pendingName = null;
        for (String raw : text.replace('．', '.').split("\\R")) {
            String line = raw.trim().replaceAll("[\\t ]+", " ")
                    .replaceAll("(?<=\\p{IsHan})\\s+(?=\\p{IsHan})", "");
            if (line.isEmpty()) continue;
            if (line.matches(".*(订单号|订单编号|手机号|收货地址|联系电话|下单时间|支付时间|预计送达|收货人).*")) { pendingName = null; continue; }
            if (line.matches(".*(实付|实际支付|支付金额|已付款|已支付|付款金额|实收).*")) {
                var paid = PAID.matcher(line);
                if (paid.find()) { BigDecimal value = safe(paid.group(1)); if (value != null) actual = value; }
                pendingName = null; continue;
            }
            if (line.matches(".*(优惠合计|优惠总额|共优惠|已优惠).*")) { discountTotal = lastMoney(line); pendingName = null; continue; }
            if (line.matches(".*(满减|红包|优惠券|共同优惠|店铺优惠).*")) {
                BigDecimal amount = lastMoney(line); if (amount != null) discountParts = discountParts.add(amount);
                pendingName = null; continue;
            }
            if (line.matches(".*(包装费|打包费|餐盒费).*")) { packaging = lastMoney(line); pendingName = null; continue; }
            if (line.matches(".*(配送费|运费).*")) { delivery = lastMoney(line); pendingName = null; continue; }
            if (line.matches(".*(合计|总计|应付|总金额|商品总额|商品金额|商品小计).*")) { pendingName = null; continue; }
            var match = ITEM.matcher(line);
            boolean found = match.matches();
            if (!found) { match = ITEM_DECIMAL.matcher(line); found = match.matches(); }
            if (found && !match.group(1).matches("[\\d\\s.xX×]+")) {
                String name = match.group(1).replaceAll("[\\s#?¥￥]+$", "").replaceAll("\\s*[xX×]\\s*\\d+\\s*$", "").trim();
                BigDecimal amount = safe(match.group(2));
                if (!name.isBlank() && amount != null) items.add(new GroupBillView.OcrItem(name, amount));
                pendingName = null;
            } else if (line.matches("[¥￥]\\s*\\d+(?:\\.\\d{1,2})?(?:元)?") && pendingName != null) {
                BigDecimal amount = lastMoney(line); if (amount != null) items.add(new GroupBillView.OcrItem(pendingName, amount));
                pendingName = null;
            } else if (line.length() <= 80 && !line.matches("[\\d\\s.xX×]+")) pendingName = line;
        }
        List<String> warnings = new ArrayList<>();
        if (actual == null) warnings.add("未识别到明确的实付金额，请根据订单页补充；合计不一定是优惠后的实付。");
        if (items.isEmpty()) warnings.add("未识别到完整餐品，请补充或修正餐品行。");
        if (packaging != null && packaging.signum() > 0) warnings.add("包装费只识别到总额，请按实际餐盒归属分配给成员。");
        warnings.add("商品归属无法从截图判断，请逐项选择购买者；识别结果可能漏项或重复，请核对后发布。");
        return new GroupBillView.Recognition(text, actual, discountTotal == null ? discountParts : discountTotal,
                delivery, packaging, items, warnings);
    }

    private static BigDecimal lastMoney(String line) {
        var match = MONEY.matcher(line);
        BigDecimal result = null;
        while (match.find()) { BigDecimal value = safe(match.group(1)); if (value != null) result = value; }
        return result;
    }
    private static BigDecimal safe(String value) {
        try {
            BigDecimal result = new BigDecimal(value.replace('．', '.'));
            return result.signum() >= 0 && result.compareTo(new BigDecimal("9999.99")) <= 0 ? result : null;
        } catch (NumberFormatException error) { return null; }
    }
}
