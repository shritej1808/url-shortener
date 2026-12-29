package com.shritej.shortener.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;

/** A short link. Serializable because it is cached (Redis serialises with JDK serialization by default). */
@Entity
@Table(indexes = @Index(columnList = "code", unique = true))
public class Link implements Serializable {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 32) private String code;
    @Column(nullable = false, length = 2048) private String targetUrl;
    @JsonIgnore @Column(nullable = false, length = 64) private String ownerTokenHash;   // SHA-256 of the manage token
    private Instant createdAt = Instant.now();
    private Instant expiresAt;
    private boolean disabled;
    private long clicks;

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String v) { code = v; }
    public String getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String v) { targetUrl = v; }
    public String getOwnerTokenHash() { return ownerTokenHash; }
    public void setOwnerTokenHash(String v) { ownerTokenHash = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant v) { expiresAt = v; }
    public boolean isDisabled() { return disabled; }
    public void setDisabled(boolean v) { disabled = v; }
    public long getClicks() { return clicks; }
    public void setClicks(long v) { clicks = v; }

    public boolean expired(Instant now) { return expiresAt != null && now.isAfter(expiresAt); }
}
