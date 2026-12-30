package com.makemytrip.demo.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class OnlineSettingsTests {

    @Test
    void anAddressWithASlashAtTheEndStillWorks() {
        CorsConfiguration cors = corsFor(" https://my-site.vercel.app/ ");
        assertThat(cors.checkOrigin("https://my-site.vercel.app")).isEqualTo("https://my-site.vercel.app");
    }

    @Test
    void otherWebsitesAreRefused() {
        assertThat(corsFor("https://my-site.vercel.app").checkOrigin("https://someone-else.example")).isNull();
    }

    @Test
    void theHostCanChooseThePort() throws IOException {
        assertThat(PropertiesLoaderUtils.loadProperties(new FileSystemResource("src/main/resources/application.properties"))
                .getProperty("server.port")).isEqualTo("${PORT:8080}");
    }

    private CorsConfiguration corsFor(String address) {
        return new SecurityConfig(null).corsConfigurationSource(address)
                .getCorsConfiguration(new MockHttpServletRequest("GET", "/flights"));
    }
}
