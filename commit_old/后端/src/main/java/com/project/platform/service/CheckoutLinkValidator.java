package com.project.platform.service;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 仅解析公开 HTTPS 链接，不请求分享地址，避免服务端代访问外部 URL。 */
public final class CheckoutLinkValidator {
    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"'，。；！？、（）【】「」]+", Pattern.CASE_INSENSITIVE);
    private CheckoutLinkValidator() {}

    public static String normalize(String text, String platform) {
        List<String> roots = switch (platform) {
            case "meituan" -> List.of("meituan.com", "dpurl.cn");
            case "taobao" -> List.of("ele.me", "taobao.com", "tb.cn");
            default -> throw new IllegalArgumentException("不支持的下单平台");
        };
        if (text == null || text.isBlank()) return "";
        if (text.length() > 6000) throw new IllegalArgumentException("分享文案过长，请只粘贴店铺链接");
        var matcher = URL.matcher(text);
        if (!matcher.find()) throw new IllegalArgumentException("请粘贴包含 HTTPS 链接的店铺分享文案");
        String candidate = matcher.group().replaceAll("[)\\]}.!,;?]+$", "");
        try {
            URI uri = new URI(candidate);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                throw new IllegalArgumentException();
            }
            String domain = host.toLowerCase(Locale.ROOT);
            if (roots.stream().noneMatch(root -> domain.equals(root) || domain.endsWith("." + root))) {
                throw new IllegalArgumentException();
            }
            String normalized = uri.toASCIIString();
            if (normalized.length() > 2048) throw new IllegalArgumentException();
            return normalized;
        } catch (Exception e) {
            throw new IllegalArgumentException("链接无效：请使用该平台官方 HTTPS 分享链接，不支持口令或其他域名");
        }
    }
}
