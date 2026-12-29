package com.shritej.shortener.analytics;

import com.shritej.shortener.domain.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Aggregates the last 30 days of clicks for one link. Bots are counted separately and excluded from the breakdowns. */
@Service
public class StatsService {
    public record Stats(String code, String targetUrl, Instant createdAt, Instant expiresAt, long totalClicks, long humanClicks30d,
                        long botClicks30d, List<Map<String, Object>> daily, Map<String, Long> devices, Map<String, Long> browsers,
                        Map<String, Long> referrers, Map<String, Long> countries) {}

    private final ClickRepository clicks;
    private final LinkRepository links;
    private final ClickRecorder recorder;

    public StatsService(ClickRepository clicks, LinkRepository links, ClickRecorder recorder) {
        this.clicks = clicks;
        this.links = links;
        this.recorder = recorder;
    }

    public Stats stats(Link stale) {
        recorder.flush();
        Link link = links.findById(stale.getId()).orElse(stale);   // reload: the flush just bumped the click counter
        Instant since = Instant.now().minus(30, ChronoUnit.DAYS);
        List<Click> all = clicks.findByLinkIdAndAtAfter(link.getId(), since);
        List<Click> humans = all.stream().filter(c -> !"bot".equals(c.getDevice())).toList();
        Map<LocalDate, Long> byDay = humans.stream().collect(Collectors.groupingBy(c -> c.getAt().atZone(ZoneOffset.UTC).toLocalDate(), Collectors.counting()));
        List<Map<String, Object>> daily = new ArrayList<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int i = 29; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            daily.add(Map.of("day", d.toString(), "clicks", byDay.getOrDefault(d, 0L)));
        }
        return new Stats(link.getCode(), link.getTargetUrl(), link.getCreatedAt(), link.getExpiresAt(), link.getClicks(),
                humans.size(), all.size() - humans.size(), daily, top(humans, Click::getDevice), top(humans, Click::getBrowser),
                top(humans, Click::getReferrer), top(humans, Click::getCountry));
    }

    private static Map<String, Long> top(List<Click> l, Function<Click, String> f) {
        return l.stream().collect(Collectors.groupingBy(c -> Optional.ofNullable(f.apply(c)).orElse("unknown"), Collectors.counting()))
                .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(10)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }
}
