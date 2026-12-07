package com.urlshortener.repository;

import com.urlshortener.model.ClickEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

/**
 * Spring Data MongoDB repository for {@link ClickEvent} analytics records.
 */
public interface ClickEventRepository extends MongoRepository<ClickEvent, String> {

    List<ClickEvent> findByShortCodeAndTimestampBetweenOrderByTimestampAsc(
            String shortCode,
            Instant from,
            Instant to
    );
}
