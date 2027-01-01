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
package com.example.application;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The OIDC login next to Basic authentication, with a custom path, HTTP root path and servlet context path. */
@QuarkusTest
@TestProfile(OidcLoginConfigurationTest.Profile.class)
class OidcLoginConfigurationTest {

    public static class Profile extends OidcWebAppProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            Map<String, String> config = new HashMap<>(super.getConfigOverrides());
            config.put("quarkus.http.auth.basic", "true");
            config.put("quarkus.http.root-path", "/root");
            config.put("quarkus.servlet.context-path", "/app");
            config.put("vaadin.security.oidc-login-path", "/sign,in");
            // A permission of the application for the same path must not open it.
            config.put("quarkus.http.auth.permission.app.paths", "/root/app/sign\\,in");
            config.put("quarkus.http.auth.permission.app.methods", "GET");
            config.put("quarkus.http.auth.permission.app.policy", "permit");
            return config;
        }
    }

    @TestHTTPResource("/")
    URI baseUri;

    @Test
    void loginPath_anonymous_redirectsToProviderInsteadOfBasicChallenge() throws Exception {
        HttpResponse<Void> response = get("/root/app/sign,in");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location").map(URI::create))
                .hasValueSatisfying(location -> assertThat(location).hasPath("/auth/realms/quarkus"));
    }

    @Test
    void defaultLoginPath_customPathConfigured_isNotUsed() throws Exception {
        assertThat(get("/root/app/oidc/login").headers().firstValue("Location")).isEmpty();
    }

    private HttpResponse<Void> get(String path) throws Exception {
        return HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(baseUri.resolve(path)).build(), HttpResponse.BodyHandlers.discarding());
    }
}
