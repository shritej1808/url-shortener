package com.shritej.shortener.web;

import com.shritej.shortener.ShortenerProperties;
import com.shritej.shortener.analytics.ClickRecorder;
import com.shritej.shortener.analytics.UserAgents;
import com.shritej.shortener.core.LinkService;
import com.shritej.shortener.domain.Click;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /{code} → 302 to the target. 302 (not 301) so browsers don't cache the redirect forever: clicks keep being
 * counted and links can be deleted or expire. Unknown → 404, expired or disabled → 410 Gone.
 */
@RestController
public class RedirectController {
    private final LinkService links;
    private final ClickRecorder recorder;
    private final ShortenerProperties props;

    public RedirectController(LinkService links, ClickRecorder recorder, ShortenerProperties props) {
        this.links = links;
        this.recorder = recorder;
        this.props = props;
    }

    @GetMapping("/{code:[A-Za-z0-9_-]{3,33}}")
    public ResponseEntity<Void> redirect(@PathVariable String code, HttpServletRequest req) {
        LinkService.Target t = links.resolve(code);
        if (t == null) return ResponseEntity.notFound().build();
        if (t.disabled() || (t.expiresAt() != null && Instant.now().isAfter(t.expiresAt()))) return ResponseEntity.status(HttpStatus.GONE).build();
        String ua = req.getHeader("User-Agent");
        recorder.record(new Click(t.id(), Instant.now(), UserAgents.device(ua), UserAgents.browser(ua),
                UserAgents.referrerHost(req.getHeader("Referer")), ClientInfo.country(req, props.trustForwardedFor())));
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(t.url()))
                .header("Cache-Control", "private, max-age=0").header("Referrer-Policy", "unsafe-url").build();
    }
}
