package com.shritej.shortener.core;

import com.shritej.shortener.ShortenerProperties;
import com.shritej.shortener.domain.*;
import java.io.Serializable;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write path (create/delete) hits the DB; the hot read path (redirect) is served from the "links" cache
 * (in-memory by default, Redis when CACHE_TYPE=redis) so a redirect normally costs zero DB queries.
 */
@Service
public class LinkService {
    /** What the redirect path needs; small and serialisable for Redis. */
    public record Target(Long id, String url, Instant expiresAt, boolean disabled) implements Serializable {}

    public record Created(String code, String shortUrl, String targetUrl, Instant expiresAt, String manageToken) {}

    public static class BadRequest extends RuntimeException { public BadRequest(String m) { super(m); } }
    public static class Conflict extends RuntimeException { public Conflict(String m) { super(m); } }

    private final LinkRepository links;
    private final ClickRepository clicks;
    private final ShortenerProperties props;

    public LinkService(LinkRepository links, ClickRepository clicks, ShortenerProperties props) {
        this.links = links;
        this.clicks = clicks;
        this.props = props;
    }

    @Transactional
    public Created create(String url, String alias, Integer expiresInDays) {
        String own = URI.create(props.baseUrl()).getHost();
        String error = UrlValidator.check(url, own, props.blockedDomains());
        if (error != null) throw new BadRequest(error);
        String code;
        if (alias != null && !alias.isBlank()) {
            if (!Codes.validAlias(alias)) throw new BadRequest("Alias must be 3-32 characters of letters, digits, '-' or '_' and not reserved");
            if (links.existsByCode(alias)) throw new Conflict("Alias '" + alias + "' is taken");
            code = alias;
        } else {
            int attempts = 0;
            do {
                code = Codes.random(props.codeLength() + (attempts > 3 ? 1 : 0));
            } while (links.existsByCode(code) && ++attempts < 10);
        }
        if (expiresInDays != null && (expiresInDays < 1 || expiresInDays > 3650)) throw new BadRequest("expiresInDays must be 1-3650");
        String token = Codes.token();
        Link l = new Link();
        l.setCode(code);
        l.setTargetUrl(url.trim());
        l.setOwnerTokenHash(Codes.sha256(token));
        if (expiresInDays != null) l.setExpiresAt(Instant.now().plusSeconds(expiresInDays * 86400L));
        links.save(l);
        return new Created(code, props.baseUrl() + "/" + code, l.getTargetUrl(), l.getExpiresAt(), token);
    }

    @Cacheable(cacheNames = "links", key = "#code", unless = "#result == null")
    public Target resolve(String code) {
        return links.findByCode(code).map(l -> new Target(l.getId(), l.getTargetUrl(), l.getExpiresAt(), l.isDisabled())).orElse(null);
    }

    public Optional<Link> owned(String code, String token) {
        return links.findByCode(code).filter(l -> Codes.tokenMatches(token, l.getOwnerTokenHash()));
    }

    @Transactional
    @CacheEvict(cacheNames = "links", key = "#code")
    public boolean delete(String code, String token) {
        Optional<Link> l = owned(code, token);
        l.ifPresent(x -> {
            clicks.deleteByLinkId(x.getId());
            links.delete(x);
        });
        return l.isPresent();
    }
}
