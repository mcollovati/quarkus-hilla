/*
 * Copyright 2026 Marco Collovati, Dario Götze
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.github.mcollovati.quarkus.hilla.security;

import java.util.Map;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OidcLoginServletTest {

    @Test
    void toPath_viewLocation_staysBelowApplicationRoot() {
        assertEquals("/", OidcLoginServlet.toPath(null));
        assertEquals("/", OidcLoginServlet.toPath(""));
        assertEquals("/orders/42?tab=a%20b&x=1", OidcLoginServlet.toPath("orders/42?tab=a%20b&x=1"));
        assertEquals("/caf%C3%A9/a%20b", OidcLoginServlet.toPath("café/a b"));
    }

    @Test
    void toPath_otherSiteOrHeaderInjection_isNeutralized() {
        assertEquals("/example.com", OidcLoginServlet.toPath("//example.com"));
        assertEquals("/example.com", OidcLoginServlet.toPath("/\\example.com"));
        assertEquals("/%5Cexample.com", OidcLoginServlet.toPath("%5Cexample.com"));
        assertEquals("/https://example.com", OidcLoginServlet.toPath("https://example.com"));
        assertEquals("/a%0D%0ASet-Cookie:x", OidcLoginServlet.toPath("a\r\nSet-Cookie:x"));
    }

    @Test
    void isCodeFlow_onlyForApplicationsThatLogUsersIn() {
        assertTrue(isCodeFlow(Map.of("quarkus.oidc.application-type", "web-app")));
        assertTrue(isCodeFlow(Map.of("quarkus.oidc.application-type", "WEB_APP")));
        assertTrue(isCodeFlow(Map.of("quarkus.oidc.application-type", "hybrid")));
        assertTrue(isCodeFlow(Map.of("quarkus.oidc.provider", "github")));
        assertFalse(isCodeFlow(Map.of()));
        assertFalse(isCodeFlow(Map.of("quarkus.oidc.application-type", "service")));
        assertFalse(isCodeFlow(Map.of("quarkus.oidc.application-type", "service", "quarkus.oidc.provider", "github")));
        assertFalse(
                isCodeFlow(Map.of("quarkus.oidc.application-type", "web-app", "quarkus.oidc.tenant-enabled", "false")));
    }

    private static boolean isCodeFlow(Map<String, String> properties) {
        return OidcLoginServlet.isCodeFlow(new SmallRyeConfigBuilder()
                .withSources(new PropertiesConfigSource(properties, "test", 100))
                .build());
    }
}
