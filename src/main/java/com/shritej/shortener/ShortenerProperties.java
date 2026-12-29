package com.shritej.shortener;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("shortener")
public record ShortenerProperties(@DefaultValue("http://localhost:8080") String baseUrl, @DefaultValue("7") int codeLength,
                                  @DefaultValue RateLimit rateLimit, List<String> blockedDomains,
                                  @DefaultValue("false") boolean trustForwardedFor) {
    public record RateLimit(@DefaultValue("20") int createPerMinute) {}
}
