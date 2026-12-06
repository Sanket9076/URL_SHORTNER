package com.urlshortener.repository;

import com.urlshortener.model.ShortUrl;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data MongoDB repository for {@link ShortUrl} documents.
 */
public interface ShortUrlRepository extends MongoRepository<ShortUrl, String> {

    Optional<ShortUrl> findByShortUrl(String shortUrl);

    boolean existsByShortUrl(String shortUrl);

    List<ShortUrl> findByUserIdOrderByCreatedAtDesc(String userId);
}
