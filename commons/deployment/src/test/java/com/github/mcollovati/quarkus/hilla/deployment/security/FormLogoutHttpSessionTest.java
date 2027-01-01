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

import java.util.List;

import io.quarkus.test.QuarkusExtensionTest;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.github.mcollovati.quarkus.hilla.deployment.security.HttpSessionLogoutTestSupport.DestroyedSessions;
import com.github.mcollovati.quarkus.hilla.deployment.security.HttpSessionLogoutTestSupport.FailingListener;

import static org.assertj.core.api.Assertions.assertThat;

import static com.github.mcollovati.quarkus.hilla.deployment.security.HttpSessionLogoutTestSupport.SESSION_COOKIE;

/** Logout invalidates the servlet session, which also holds the Vaadin session. */
class FormLogoutHttpSessionTest {

    private static final String COOKIE = "quarkus-credential";

    @RegisterExtension
    static final QuarkusExtensionTest config =
            FormProgrammaticTestSupport.extension(true, HttpSessionLogoutTestSupport.classes());

    @BeforeAll
    static void setupUsers() {
        FormProgrammaticTestSupport.setupUsers();
    }

    @BeforeEach
    void clearRecords() {
        DestroyedSessions.BEAN_OWNERS.clear();
        DestroyedSessions.VAADIN_EVENTS.clear();
    }

    @Test
    void logout_authenticated_invalidatesOnlyTheSessionOfTheRequest() {
        String credential = FormProgrammaticTestSupport.login(COOKIE);
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");
        String otherSessionId = HttpSessionLogoutTestSupport.createSession("other-browser");

        Response response = HttpSessionLogoutTestSupport.request()
                .cookie(COOKIE, credential)
                .cookie(SESSION_COOKIE, sessionId)
                .post("/logout");

        assertThat(FormProgrammaticTestSupport.expiresCookie(response, COOKIE)).isTrue();
        assertThat(HttpSessionLogoutTestSupport.owner(sessionId)).isEqualTo("none");
        assertThat(HttpSessionLogoutTestSupport.owner(otherSessionId)).isEqualTo("other-browser");
    }

    @Test
    void logout_credentialExpired_invalidatesSession() {
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");
        HttpSessionLogoutTestSupport.request().cookie(SESSION_COOKIE, sessionId).post("/logout");
        assertThat(HttpSessionLogoutTestSupport.owner(sessionId)).isEqualTo("none");
    }

    @Test
    void logout_destroyCallbacks_runWithRequestContextOnBlockingThread() {
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");
        HttpSessionLogoutTestSupport.request().cookie(SESSION_COOKIE, sessionId).post("/logout");
        assertThat(DestroyedSessions.BEAN_OWNERS)
                .containsExactly("first-user, blocking allowed: true, request context active: true");
    }

    @Test
    void logout_openUi_disconnectsPushAndDestroysVaadinSession() {
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");
        openUi(sessionId);

        HttpSessionLogoutTestSupport.request().cookie(SESSION_COOKIE, sessionId).post("/logout");

        assertThat(DestroyedSessions.VAADIN_EVENTS)
                // Without a post-logout redirect, Vaadin answers the request with a new session.
                .startsWith("UI detached", "push disconnected", "Vaadin session destroyed");
    }

    @Test
    void logout_failingDestroyListener_completesLogoutAndDestroysVaadinSession() {
        for (FailingListener.Mode mode :
                List.of(FailingListener.Mode.SESSION_DESTROYED, FailingListener.Mode.VAADIN_SESSION_REMOVED)) {
            clearRecords();
            String credential = FormProgrammaticTestSupport.login(COOKIE);
            String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");
            openUi(sessionId);

            FailingListener.mode = mode;
            Response response;
            try {
                response = HttpSessionLogoutTestSupport.request()
                        .cookie(COOKIE, credential)
                        .cookie(SESSION_COOKIE, sessionId)
                        .post("/logout");
            } finally {
                FailingListener.mode = FailingListener.Mode.NEVER;
            }

            assertThat(response.statusCode()).isLessThan(500);
            assertThat(FormProgrammaticTestSupport.expiresCookie(response, COOKIE))
                    .isTrue();
            assertThat(HttpSessionLogoutTestSupport.owner(sessionId)).isEqualTo("none");
            assertThat(DestroyedSessions.VAADIN_EVENTS)
                    .as("%s", mode)
                    .startsWith("UI detached", "push disconnected", "Vaadin session destroyed")
                    .doesNotHaveDuplicates();
        }
    }

    @Test
    void logout_failingDestroyListener_invalidatesAllSessionsOfTheRequest() {
        String sessionId = HttpSessionLogoutTestSupport.createSession("first-user");
        String otherPathSessionId = HttpSessionLogoutTestSupport.createSession("first-user");

        FailingListener.mode = FailingListener.Mode.SESSION_DESTROYED;
        try {
            // A browser sends several cookies with the same name if their paths differ.
            HttpSessionLogoutTestSupport.request()
                    .header("Cookie", "%1$s=%2$s; %1$s=%3$s".formatted(SESSION_COOKIE, sessionId, otherPathSessionId))
                    .post("/logout");
        } finally {
            FailingListener.mode = FailingListener.Mode.NEVER;
        }

        assertThat(HttpSessionLogoutTestSupport.owner(sessionId)).isEqualTo("none");
        assertThat(HttpSessionLogoutTestSupport.owner(otherPathSessionId)).isEqualTo("none");
    }

    @Test
    void logout_withoutUsableSession_expiresCredential() {
        String credential = FormProgrammaticTestSupport.login(COOKIE);
        Response noSession = FormProgrammaticTestSupport.logout(COOKIE, credential);
        assertThat(FormProgrammaticTestSupport.expiresCookie(noSession, COOKIE)).isTrue();
        assertThat(noSession.statusCode()).isLessThan(500);

        Response unknownSession = HttpSessionLogoutTestSupport.request()
                .cookie(COOKIE, credential)
                .cookie(SESSION_COOKIE, "unknown")
                .post("/logout");
        assertThat(FormProgrammaticTestSupport.expiresCookie(unknownSession, COOKIE))
                .isTrue();
        assertThat(unknownSession.statusCode()).isEqualTo(noSession.statusCode());
    }

    // The bootstrap request creates a Vaadin session in the servlet session, see VaadinObserver.
    private static void openUi(String sessionId) {
        HttpSessionLogoutTestSupport.request()
                .cookie(SESSION_COOKIE, sessionId)
                .queryParam("v-r", "init")
                .queryParam("location", "")
                .get("/");
        assertThat(DestroyedSessions.VAADIN_EVENTS).containsExactly("UI opened");
        DestroyedSessions.VAADIN_EVENTS.clear();
    }
}
