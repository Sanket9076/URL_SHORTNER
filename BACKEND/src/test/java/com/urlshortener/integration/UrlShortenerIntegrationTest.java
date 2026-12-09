package com.urlshortener.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urlshortener.model.ClickEvent;
import com.urlshortener.model.ShortUrl;
import com.urlshortener.model.User;
import com.urlshortener.repository.ShortUrlRepository;
import com.urlshortener.repository.UserRepository;
import com.urlshortener.service.ClickCounterService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests backed by real MongoDB and Redis Testcontainers.
 * Skipped automatically if Docker is unavailable in the local environment.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class UrlShortenerIntegrationTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer(DockerImageName.parse("mongo:7"));

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("app.rate-limit.create-capacity", () -> "5");
        registry.add("app.rate-limit.create-window-seconds", () -> "60");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ClickCounterService clickCounterService;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ShortUrlRepository shortUrlRepository;

    @Test
    void cachesRedirectInvalidatesOnEditAndFlushesAnalytics() throws Exception {
        Cookie authCookie = registerAndGetCookie("it-cache@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/create")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com/initial","slug":"it-cache"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String shortCode = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("shortCode").asText();

        assertThat(redisTemplate.opsForValue().get("url:dest:" + shortCode))
                .isEqualTo("https://example.com/initial");

        mockMvc.perform(get("/" + shortCode)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0) Chrome/125.0")
                        .header("CF-IPCountry", "IN"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/initial"));

        // Wait briefly for @Async click buffering and ClickEvent persistence, then flush
        Thread.sleep(400);
        clickCounterService.flushBufferedClicks();

        MvcResult listResult = mockMvc.perform(get("/api/user/urls").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.urls[0].clicks").value(1))
                .andReturn();

        String urlId = objectMapper.readTree(listResult.getResponse().getContentAsString())
                .get("urls").get(0).get("id").asText();

        mockMvc.perform(get("/api/urls/" + urlId + "/analytics?days=30").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(1))
                .andExpect(jsonPath("$.countries[0].name").value("IN"));

        mockMvc.perform(patch("/api/urls/" + urlId)
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com/updated"}
                                """))
                .andExpect(status().isOk());

        assertThat(redisTemplate.opsForValue().get("url:dest:" + shortCode))
                .isEqualTo("https://example.com/updated");
    }

    @Test
    void enforcesMaxClicksAndRateLimiting() throws Exception {
        Cookie authCookie = registerAndGetCookie("it-limit@example.com");
        String futureExpiry = Instant.now().plus(1, ChronoUnit.DAYS).toString();

        mockMvc.perform(post("/api/create")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com/one","slug":"it-once","maxClicks":1,"expiresAt":"%s"}
                                """.formatted(futureExpiry)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/it-once")).andExpect(status().isFound());
        Thread.sleep(300);
        mockMvc.perform(get("/it-once")).andExpect(status().isGone());

        // Trigger rate limit (capacity=5 per window for IP)
        for (int i = 0; i < 6; i++) {
            MvcResult res = mockMvc.perform(post("/api/create")
                            .header("X-Forwarded-For", "198.51.100.77")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"url":"https://example.com/rl/%d"}
                                    """.formatted(i)))
                    .andReturn();
            if (i == 5) {
                assertThat(res.getResponse().getStatus()).isEqualTo(429);
                assertThat(res.getResponse().getHeader("Retry-After")).isNotBlank();
            }
        }
    }

    @Test
    void startupIndexesAreCreatedAndDuplicatesAreRejected() throws Exception {
        List<IndexInfo> userIndexes = mongoTemplate.indexOps(User.class).getIndexInfo();
        assertThat(userIndexes).anyMatch(idx ->
                idx.isUnique() && idx.getIndexFields().stream().anyMatch(f -> "email".equals(f.getKey())));

        List<IndexInfo> urlIndexes = mongoTemplate.indexOps(ShortUrl.class).getIndexInfo();
        assertThat(urlIndexes).anyMatch(idx ->
                idx.isUnique() && idx.getIndexFields().stream().anyMatch(f -> "short_url".equals(f.getKey())));

        List<IndexInfo> clickIndexes = mongoTemplate.indexOps(ClickEvent.class).getIndexInfo();
        assertThat(clickIndexes).anyMatch(idx ->
                idx.getIndexFields().size() == 2
                        && "url_id".equals(idx.getIndexFields().get(0).getKey())
                        && "timestamp".equals(idx.getIndexFields().get(1).getKey()));
        assertThat(clickIndexes).anyMatch(idx ->
                idx.getExpireAfter().isPresent()
                        && idx.getIndexFields().stream().anyMatch(f -> "timestamp".equals(f.getKey())));

        Cookie authCookie = registerAndGetCookie("dup-check@example.com");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Dup","email":"dup-check@example.com","password":"password123"}
                                """))
                .andExpect(status().isConflict());

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        userRepository.save(new User("RawDup", "dup-check@example.com", "hashed")))
                .isInstanceOf(DuplicateKeyException.class);

        mockMvc.perform(post("/api/create")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com/1","slug":"dup-slug"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/create")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com/2","slug":"dup-slug"}
                                """))
                .andExpect(status().isConflict());

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        shortUrlRepository.save(new ShortUrl("https://example.com/3", "dup-slug", "u1")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    private Cookie registerAndGetCookie(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Tester","email":"%s","password":"password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("user").get("email").asText()).isEqualTo(email);
        return result.getResponse().getCookie("accessToken");
    }
}
