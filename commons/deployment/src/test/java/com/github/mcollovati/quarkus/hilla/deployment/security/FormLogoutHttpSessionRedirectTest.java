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
package com.github.mcollovati.quarkus.hilla.deployment.security;

import java.time.Duration;
import java.util.stream.Stream;

import io.quarkus.test.QuarkusExtensionTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.mcollovati.quarkus.hilla.deployment.security.HttpSessionLogoutTestSupport.DestroyedSessions;

import static org.assertj.core.api.Assertions.assertThat;

import static com.github.mcollovati.quarkus.hilla.deployment.security.HttpSessionLogoutTestSupport.SESSION_COOKIE;

/**
 * The redirect after logout is sent when the servlet session is completely invalidated, also if another authentication
 * mechanism on the logout path sends it.
 */
class FormLogoutHttpSessionRedirectTest {

    private static final String COOKIE = "quarkus-credential";

    @RegisterExtension
    static final QuarkusExtensionTest config = extension(true);

    static QuarkusExtensionTest extension(boolean proactive) {
        Class<?>[] otherClasses = {
            FormLogoutHttpSessionRedirectTest.class,
            FormLogoutSharedPathTest.class,
            FormLogoutSharedPathTest.Configuration.class,
            FormLogoutSharedPathTest.OtherMechanism.class
        };
        return FormProgrammaticTestSupport.extension(
                        true,
                        Stream.of(HttpSessionLogoutTestSupport.classes(), otherClasses)
                                .flatMap(Stream::of)
                                .toArray(Class<?>[]::new))
                .overrideConfigKey("quarkus.http.auth.proactive", String.valueOf(proactive))
                .overrideConfigKey("vaadin.security.post-logout-redirect-uri", "/goodbye");
    }

    @BeforeAll
    static void setup() {
        FormProgrammaticTestSupport.setupUsers();
        DestroyedSessions.beanDestroyDuration = Duration.ofSeconds(1);
    }

    @AfterAll
    static void resetDestroyDuration() {
        DestroyedSessions.beanDestroyDuration = Duration.ZERO;
    }

    @Test
    void logout_postLogoutRedirect_waitsForInvalidation() {
        assertThat(logout("/logout").header("Location")).endsWith("/goodbye");
    }

    @Test
    void logout_otherMechanismRedirects_waitsForInvalidation() {
        assertThat(logout("/logout?provider").header("Location")).isEqualTo("https://provider.example.com/logout");
    }

    private static Response logout(String path) {
        DestroyedSessions.BEAN_OWNERS.clear();
        String credential = FormProgrammaticTestSupport.login(COOKIE);
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");

        Response response = HttpSessionLogoutTestSupport.request()
                .cookie(COOKIE, credential)
                .cookie(SESSION_COOKIE, sessionId)
                .post(path);

        // Recorded at the end of the invalidation, so it is missing if the response did not wait.
        assertThat(DestroyedSessions.BEAN_OWNERS).hasSize(1);
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(FormProgrammaticTestSupport.expiresCookie(response, COOKIE)).isTrue();
        assertThat(HttpSessionLogoutTestSupport.owner(sessionId)).isEqualTo("none");
        return response;
    }
}
