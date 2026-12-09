package com.urlshortener.config;

import com.mongodb.MongoCommandException;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.UncategorizedMongoDbException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.CompoundIndexDefinition;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexDefinition;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.stereotype.Component;
import org.bson.Document;

import java.util.List;

/**
 * Ensures required MongoDB indexes exist on startup even when {@code auto-index-creation}
 * is disabled, avoiding conflicts with legacy index names.
 */
@Component
public class MongoIndexConfig implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MongoIndexConfig.class);
    private static final int INDEX_OPTIONS_CONFLICT_CODE = 85;

    private final MongoTemplate mongoTemplate;

    public MongoIndexConfig(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureIndexSafe(User.class, "email", true,
                new Index().on("email", Sort.Direction.ASC).unique().named("idx_users_email_unique"));

        ensureIndexSafe(ShortUrl.class, "short_url", true,
                new Index().on("short_url", Sort.Direction.ASC).unique().named("idx_short_urls_code_unique"));

        ensureIndexSafe(ShortUrl.class, "user_id", false,
                new Index().on("user_id", Sort.Direction.ASC).named("idx_short_urls_user_id"));

        Document compoundKeys = new Document("url_id", 1).append("timestamp", -1);
        ensureCompoundIndexSafe(ClickEvent.class,
                new CompoundIndexDefinition(compoundKeys).named("idx_click_events_url_ts"));
    }

    private void ensureIndexSafe(
            Class<?> entityClass,
            String fieldName,
            boolean unique,
            IndexDefinition definition
    ) {
        try {
            List<IndexInfo> existing = mongoTemplate.indexOps(entityClass).getIndexInfo();
            boolean alreadyCovered = existing.stream().anyMatch(info ->
                    info.getIndexFields().size() == 1
                            && fieldName.equals(info.getIndexFields().get(0).getKey())
                            && (!unique || info.isUnique()));
            if (alreadyCovered) {
                return;
            }
            mongoTemplate.indexOps(entityClass).ensureIndex(definition);
        } catch (UncategorizedMongoDbException ex) {
            if (isIndexOptionsConflict(ex)) {
                log.warn("Index on {}.{} already exists with different options/name; keeping existing index.",
                        entityClass.getSimpleName(), fieldName);
                return;
            }
            throw ex;
        }
    }

    private void ensureCompoundIndexSafe(Class<?> entityClass, IndexDefinition definition) {
        try {
            mongoTemplate.indexOps(entityClass).ensureIndex(definition);
        } catch (UncategorizedMongoDbException ex) {
            if (isIndexOptionsConflict(ex)) {
                log.warn("Compound index on {} already exists with different name; keeping existing index.",
                        entityClass.getSimpleName());
                return;
            }
            throw ex;
        }
    }

    private static boolean isIndexOptionsConflict(UncategorizedMongoDbException ex) {
        Throwable cause = ex.getCause();
        return cause instanceof MongoCommandException mce && mce.getCode() == INDEX_OPTIONS_CONFLICT_CODE;
    }
}
