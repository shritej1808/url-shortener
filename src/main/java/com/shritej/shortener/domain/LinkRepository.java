package com.shritej.shortener.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LinkRepository extends JpaRepository<Link, Long> {
    Optional<Link> findByCode(String code);
    boolean existsByCode(String code);

    @Modifying
    @Query("update Link l set l.clicks = l.clicks + :n where l.id = :id")
    int addClicks(@Param("id") Long id, @Param("n") long n);
}
