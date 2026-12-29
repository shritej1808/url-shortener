package com.shritej.shortener.web;

import com.shritej.shortener.ShortenerProperties;
import com.shritej.shortener.analytics.StatsService;
import com.shritej.shortener.core.LinkService;
import com.shritej.shortener.core.Qr;
import com.shritej.shortener.core.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Anyone can create a link (rate-limited per IP). Creation returns a one-time {@code manageToken}; only its SHA-256 is
 * stored. Stats and delete require that token in X-Manage-Token, so links are private to whoever created them without user accounts.
 */
@RestController
@RequestMapping("/api/links")
public class ApiController {
    public record CreateRequest(String url, String alias, Integer expiresInDays) {}

    private final LinkService links;
    private final StatsService stats;
    private final ShortenerProperties props;
    private final RateLimiter limiter;

    public ApiController(LinkService links, StatsService stats, ShortenerProperties props) {
        this.links = links;
        this.stats = stats;
        this.props = props;
        this.limiter = new RateLimiter(props.rateLimit().createPerMinute(), System::nanoTime);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateRequest body, HttpServletRequest req) {
        if (!limiter.tryAcquire(ClientInfo.ip(req, props.trustForwardedFor())))
            return ResponseEntity.status(429).header("Retry-After", "60").body(Map.of("error", "Too many links created, slow down"));
        try {
            return ResponseEntity.status(201).body(links.create(body.url(), body.alias(), body.expiresInDays()));
        } catch (LinkService.BadRequest e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (LinkService.Conflict e) {
            return ResponseEntity.status(409).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{code}/stats")
    public ResponseEntity<?> stats(@PathVariable String code, @RequestHeader(value = "X-Manage-Token", required = false) String token) {
        return links.owned(code, token).<ResponseEntity<?>>map(l -> ResponseEntity.ok(stats.stats(l)))
                .orElse(ResponseEntity.status(403).body(Map.of("error", "Unknown link or wrong manage token")));
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<?> delete(@PathVariable String code, @RequestHeader(value = "X-Manage-Token", required = false) String token) {
        return links.delete(code, token) ? ResponseEntity.noContent().build()
                : ResponseEntity.status(403).body(Map.of("error", "Unknown link or wrong manage token"));
    }

    @GetMapping(value = "/{code}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@PathVariable String code, @RequestParam(defaultValue = "320") int size) {
        if (links.resolve(code) == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().header("Cache-Control", "public, max-age=86400")
                .body(Qr.png(props.baseUrl() + "/" + code, Math.max(120, Math.min(size, 1024))));
    }
}
