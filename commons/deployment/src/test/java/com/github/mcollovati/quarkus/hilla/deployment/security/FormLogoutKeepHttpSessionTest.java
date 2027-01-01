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

import io.quarkus.test.QuarkusExtensionTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.assertj.core.api.Assertions.assertThat;

import static com.github.mcollovati.quarkus.hilla.deployment.security.HttpSessionLogoutTestSupport.SESSION_COOKIE;

/** Logout keeps the servlet session with {@code vaadin.security.logout-invalidate-session=false}. */
class FormLogoutKeepHttpSessionTest {

    private static final String COOKIE = "quarkus-credential";

    @RegisterExtension
    static final QuarkusExtensionTest config = FormProgrammaticTestSupport.extension(
                    true, HttpSessionLogoutTestSupport.classes())
            .overrideConfigKey("vaadin.security.logout-invalidate-session", "false");

    @BeforeAll
    static void setupUsers() {
        FormProgrammaticTestSupport.setupUsers();
    }

    @Test
    void logout_invalidateSessionDisabled_keepsSession() {
        String credential = FormProgrammaticTestSupport.login(COOKIE);
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");

        Response response = HttpSessionLogoutTestSupport.request()
                .cookie(COOKIE, credential)
                .cookie(SESSION_COOKIE, sessionId)
                .post("/logout");

        assertThat(FormProgrammaticTestSupport.expiresCookie(response, COOKIE)).isTrue();
        assertThat(HttpSessionLogoutTestSupport.owner(sessionId)).isEqualTo("first-user");
    }
}
