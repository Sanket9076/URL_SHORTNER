package com.urlshortener.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserAgentParserTest {

    @Test
    void detectsDesktopChromeOnWindows() {
        UserAgentParser.ParsedUserAgent parsed = UserAgentParser.parse(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"
        );
        assertThat(parsed.deviceType()).isEqualTo("Desktop");
        assertThat(parsed.browser()).isEqualTo("Chrome");
        assertThat(parsed.os()).isEqualTo("Windows");
    }

    @Test
    void detectsMobileSafariOnIos() {
        UserAgentParser.ParsedUserAgent parsed = UserAgentParser.parse(
                "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
        );
        assertThat(parsed.deviceType()).isEqualTo("Mobile");
        assertThat(parsed.browser()).isEqualTo("Safari");
        assertThat(parsed.os()).isEqualTo("iOS");
    }

    @Test
    void handlesBlankUserAgent() {
        UserAgentParser.ParsedUserAgent parsed = UserAgentParser.parse(null);
        assertThat(parsed.deviceType()).isEqualTo("Unknown");
        assertThat(parsed.browser()).isEqualTo("Other");
        assertThat(parsed.os()).isEqualTo("Other");
    }
}
