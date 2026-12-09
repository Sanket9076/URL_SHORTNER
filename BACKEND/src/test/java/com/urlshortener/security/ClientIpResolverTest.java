package com.urlshortener.security;

import com.urlshortener.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    @Test
    void ignoresSpoofedForwardedHeaderWhenTrustedProxyCountIsZero() {
        AppProperties props = new AppProperties();
        props.setTrustedProxyCount(0);
        ClientIpResolver resolver = new ClientIpResolver(props);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.10");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 5.6.7.8");

        assertThat(resolver.resolve(request)).isEqualTo("198.51.100.10");
    }

    @Test
    void stripsRightMostTrustedProxyHopsAndIgnoresSpoofedPrefix() {
        AppProperties props = new AppProperties();
        props.setTrustedProxyCount(1);
        ClientIpResolver resolver = new ClientIpResolver(props);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 203.0.113.9");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.9");

        props.setTrustedProxyCount(2);
        request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 203.0.113.9, 10.0.0.1");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.9");
    }
}
