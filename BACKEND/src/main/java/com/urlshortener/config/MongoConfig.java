package com.urlshortener.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Enables automatic {@code @CreatedDate} auditing for MongoDB documents.
 */
@Configuration
@EnableMongoAuditing
public class MongoConfig {
}
