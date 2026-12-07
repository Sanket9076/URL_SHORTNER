package com.urlshortener.service;

import com.urlshortener.config.AppProperties;
import com.urlshortener.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class UrlValidationServiceTest {

    private AppProperties properties;
    private UrlValidationService validationService;

    @BeforeEach
    void setUp() {
        properties = new AppProperties();
        properties.setUrlMaxLength(2048);
        validationService = new UrlValidationService(properties);
    }

    @Test
    void allowsValidHttpAndHttpsUrls() {
        assertThat(validationService.validateAndNormalize("  https://example.com/path?q=1  "))
                .isEqualTo("https://example.com/path?q=1");
    }

    @Test
    void blocksJavascriptFtpAndMalformedUrls() {
        assertThatThrownBy(() -> validationService.validateAndNormalize("javascript:alert(1)"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validationService.validateAndNormalize("ftp://example.com/file"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validationService.validateAndNormalize("not-a-url"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void blocksUrlsExceedingMaxLength() {
        properties.setUrlMaxLength(40);
        String longUrl = "https://example.com/" + "a".repeat(50);

        assertThatThrownBy(() -> validationService.validateAndNormalize(longUrl))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("maximum length");
    }

    @Test
    void blocksLocalhostAndPrivateIpAddresses() {
        assertThatThrownBy(() -> validationService.validateAndNormalize("http://localhost:8080/admin"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validationService.validateAndNormalize("http://127.0.0.1/test"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validationService.validateAndNormalize("http://192.168.1.10/login"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validationService.validateAndNormalize("http://10.0.0.5/internal"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> validationService.validateAndNormalize("http://169.254.169.254/latest/meta-data"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void flagsUnsafeUrlWhenSafeBrowsingEnabled() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        properties.getSafeBrowsing().setEnabled(true);
        properties.getSafeBrowsing().setApiKey("test-key");
        properties.getSafeBrowsing().setEndpoint("https://safebrowsing.test/v4/threatMatches:find");

        UrlValidationService serviceWithMock = new UrlValidationService(properties, builder.build());

        server.expect(requestTo("https://safebrowsing.test/v4/threatMatches:find?key=test-key"))
                .andRespond(withSuccess("""
                        {"matches":[{"threatType":"MALWARE"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> serviceWithMock.validateAndNormalize("https://malware.example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Safe Browsing");

        server.verify();
    }
}
