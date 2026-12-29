package com.shritej.shortener.domain;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClickRepository extends JpaRepository<Click, Long> {
    List<Click> findByLinkIdAndAtAfter(Long linkId, Instant after);
    void deleteByLinkId(Long linkId);
}
