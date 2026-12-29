package com.shritej.shortener.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** One redirect. No IP address is stored (privacy): only coarse device, browser, referrer host and country. */
@Entity
@Table(indexes = {@Index(columnList = "linkId,at")})
public class Click {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private Long linkId;
    private Instant at;
    private String device;     // mobile | tablet | desktop | bot
    private String browser;
    private String referrer;   // host only
    private String country;    // ISO-3166 alpha-2 from a trusted proxy header, else "??"

    protected Click() {}

    public Click(Long linkId, Instant at, String device, String browser, String referrer, String country) {
        this.linkId = linkId;
        this.at = at;
        this.device = device;
        this.browser = browser;
        this.referrer = referrer;
        this.country = country;
    }

    public Long getLinkId() { return linkId; }
    public Instant getAt() { return at; }
    public String getDevice() { return device; }
    public String getBrowser() { return browser; }
    public String getReferrer() { return referrer; }
    public String getCountry() { return country; }
}
