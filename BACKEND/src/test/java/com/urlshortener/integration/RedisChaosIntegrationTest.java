package com.urlshortener.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Chaos integration test verifying that redirects (302) and analytics continue working
 * seamlessly by falling back to MongoDB when Redis goes down mid-flight.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RedisChaosIntegrationTest {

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
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void redirectsAndAnalyticsContinueWorkingWhenRedisStopsMidTest() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Chaos","email":"chaos@example.com","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        Cookie authCookie = regResult.getResponse().getCookie("accessToken");

        mockMvc.perform(post("/api/create")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com/chaos","slug":"chaos-link"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/chaos-link"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/chaos"));

        // Stop Redis mid-test to simulate an outage
        REDIS.stop();

        mockMvc.perform(get("/chaos-link"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/chaos"));

        MvcResult listResult = mockMvc.perform(get("/api/user/urls").cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn();
        String urlId = objectMapper.readTree(listResult.getResponse().getContentAsString())
                .get("urls").get(0).get("id").asText();

        mockMvc.perform(get("/api/urls/" + urlId + "/analytics?days=30").cookie(authCookie))
                .andExpect(status().isOk());
    }
}
