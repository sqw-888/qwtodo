package com.project.platform.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutLinkValidatorTest {
    @Test void extractsOfficialLinksFromShareText() {
        assertEquals("https://dpurl.cn/Ab12", CheckoutLinkValidator.normalize("来拼单 https://dpurl.cn/Ab12。复制打开", "meituan"));
        assertEquals("https://e.tb.cn/h.A12?tk=123", CheckoutLinkValidator.normalize("店铺分享 https://e.tb.cn/h.A12?tk=123", "taobao"));
        assertEquals("https://h5.ele.me/shop?id=1", CheckoutLinkValidator.normalize("https://h5.ele.me/shop?id=1", "taobao"));
    }

    @Test void emptyInputRestoresPlatformEntry() {
        assertEquals("", CheckoutLinkValidator.normalize(null, "meituan"));
        assertEquals("", CheckoutLinkValidator.normalize("  ", "taobao"));
    }

    @Test void rejectsUnsafeProtocolsLookalikesCredentialsAndCrossPlatformLinks() {
        for (String link : new String[]{"javascript:alert(1)", "data:text/html,hello", "http://meituan.com/shop",
                "https://meituan.com.evil.example/shop", "https://evilmeituan.com/shop",
                "https://meituan.com@evil.example", "https://user@meituan.com/",
                "https://meituan.com:444/", "https://e.tb.cn/test", "仅复制这条口令"}) {
            assertThrows(IllegalArgumentException.class, () -> CheckoutLinkValidator.normalize(link, "meituan"), link);
        }
    }

    @Test void rejectsUnsupportedPlatformAndOversizedInput() {
        assertThrows(IllegalArgumentException.class, () -> CheckoutLinkValidator.normalize("", "other"));
        assertThrows(IllegalArgumentException.class, () -> CheckoutLinkValidator.normalize("a".repeat(6001), "meituan"));
    }
}
