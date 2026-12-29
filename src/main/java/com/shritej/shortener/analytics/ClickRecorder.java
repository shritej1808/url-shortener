package com.shritej.shortener.analytics;

import com.shritej.shortener.domain.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps redirects fast: clicks are queued in memory and written in batches every second (and before stats are read).
 * Trade-off: up to ~1s of clicks can be lost if the process is killed; acceptable for analytics.
 */
@Component
public class ClickRecorder {
    private final ConcurrentLinkedQueue<Click> queue = new ConcurrentLinkedQueue<>();
    private final ClickRepository clicks;
    private final LinkRepository links;

    public ClickRecorder(ClickRepository clicks, LinkRepository links) {
        this.clicks = clicks;
        this.links = links;
    }

    public void record(Click c) { queue.add(c); }

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public synchronized int flush() {
        List<Click> batch = new ArrayList<>();
        Click c;
        while ((c = queue.poll()) != null && batch.size() < 5000) batch.add(c);
        if (batch.isEmpty()) return 0;
        clicks.saveAll(batch);
        Map<Long, Long> counts = batch.stream().filter(x -> !"bot".equals(x.getDevice()))
                .collect(Collectors.groupingBy(Click::getLinkId, Collectors.counting()));
        counts.forEach(links::addClicks);
        return batch.size();
    }
}
