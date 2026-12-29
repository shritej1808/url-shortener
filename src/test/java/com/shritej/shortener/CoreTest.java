package com.shritej.shortener;

import static org.assertj.core.api.Assertions.assertThat;

import com.shritej.shortener.analytics.UserAgents;
import com.shritej.shortener.core.Codes;
import com.shritej.shortener.core.RateLimiter;
import com.shritej.shortener.core.UrlValidator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CoreTest {
    @Test
    void codesAndTokens() {
        assertThat(Codes.base62(0)).isEqualTo("0");
        assertThat(Codes.base62(61)).isEqualTo("z");
        assertThat(Codes.base62(62)).isEqualTo("10");
        assertThat(Codes.random(7)).matches("[0-9A-Za-z]{7}");
        assertThat(Codes.validAlias("launch-2026")).isTrue();
        assertThat(Codes.validAlias("api")).isFalse();
        assertThat(Codes.validAlias("a b")).isFalse();
        String t = Codes.token();
        assertThat(Codes.tokenMatches(t, Codes.sha256(t))).isTrue();
        assertThat(Codes.tokenMatches("x", Codes.sha256(t))).isFalse();
    }

    @Test
    void urlValidation() {
        List<String> blocked = List.of("bit.ly");
        assertThat(UrlValidator.check("https://example.com/x?y=1", "sho.rt", blocked)).isNull();
        assertThat(UrlValidator.check("javascript:alert(1)", "sho.rt", blocked)).contains("http");
        assertThat(UrlValidator.check("https://bank.com@evil.example/", "sho.rt", blocked)).contains("credentials");
        assertThat(UrlValidator.check("https://sho.rt/abc", "sho.rt", blocked)).contains("this shortener");
        assertThat(UrlValidator.check("https://x.bit.ly/abc", "sho.rt", blocked)).contains("bit.ly");
        assertThat(UrlValidator.check("https://nodot/", "sho.rt", blocked)).contains("host");
    }

    @Test
    void tokenBucketRefillsOverTime() {
        AtomicLong now = new AtomicLong(0);
        RateLimiter rl = new RateLimiter(2, now::get);
        assertThat(rl.tryAcquire("ip")).isTrue();
        assertThat(rl.tryAcquire("ip")).isTrue();
        assertThat(rl.tryAcquire("ip")).isFalse();
        assertThat(rl.tryAcquire("other")).isTrue();
        now.addAndGet(30_000_000_000L);           // 30s → one token back at 2/min
        assertThat(rl.tryAcquire("ip")).isTrue();
        assertThat(rl.tryAcquire("ip")).isFalse();
    }

    @Test
    void userAgentClassification() {
        String iphone = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";
        String chromeWin = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Safari/537.36";
        assertThat(UserAgents.device(iphone)).isEqualTo("mobile");
        assertThat(UserAgents.browser(iphone)).isEqualTo("Safari");
        assertThat(UserAgents.device(chromeWin)).isEqualTo("desktop");
        assertThat(UserAgents.browser(chromeWin)).isEqualTo("Chrome");
        assertThat(UserAgents.device("WhatsApp/2.23")).isEqualTo("bot");
        assertThat(UserAgents.referrerHost("https://www.linkedin.com/feed/")).isEqualTo("linkedin.com");
        assertThat(UserAgents.referrerHost(null)).isEqualTo("direct");
    }
}
