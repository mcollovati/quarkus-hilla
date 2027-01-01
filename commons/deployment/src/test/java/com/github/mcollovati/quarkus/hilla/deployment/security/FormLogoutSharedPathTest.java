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

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.util.Set;

import io.quarkus.security.AuthenticationRedirectException;
import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.AuthenticationRequest;
import io.quarkus.test.QuarkusExtensionTest;
import io.quarkus.vertx.http.runtime.security.ChallengeData;
import io.quarkus.vertx.http.runtime.security.HttpAuthenticationMechanism;
import io.quarkus.vertx.http.security.HttpSecurity;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import io.smallrye.mutiny.Uni;
import io.vertx.core.http.Cookie;
import io.vertx.ext.web.RoutingContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Another authentication mechanism handles the logout path as well, with a higher priority than form login. It is called
 * also when {@code vaadin.security.post-logout-redirect-uri} is set.
 */
class FormLogoutSharedPathTest {

    private static final String COOKIE = "quarkus-credential";

    @RegisterExtension
    static final QuarkusExtensionTest config = extension(true);

    static QuarkusExtensionTest extension(boolean proactive) {
        return FormProgrammaticTestSupport.extension(
                        true, FormLogoutSharedPathTest.class, Configuration.class, OtherMechanism.class)
                .overrideConfigKey("quarkus.http.auth.proactive", String.valueOf(proactive))
                .overrideConfigKey("vaadin.security.post-logout-redirect-uri", "/goodbye");
    }

    @BeforeAll
    static void setupUsers() {
        FormProgrammaticTestSupport.setupUsers();
    }

    @Test
    void logout_otherMechanismPassesOn_bothSessionsEndAndRedirects() {
        Response response = logout("/logout");

        assertThat(FormProgrammaticTestSupport.expiresCookie(response, COOKIE)).isTrue();
        assertThat(FormProgrammaticTestSupport.expiresCookie(response, OtherMechanism.COOKIE))
                .isTrue();
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.header("Location")).endsWith("/goodbye");
    }

    @Test
    void logout_otherMechanismRedirects_itsRedirectIsKept() {
        Response response = logout("/logout?provider");

        assertThat(FormProgrammaticTestSupport.expiresCookie(response, COOKIE)).isTrue();
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.header("Location")).isEqualTo("https://provider.example.com/logout");
    }

    @Test
    void logout_typescriptHeader_keepsRedirect() {
        Response response = logout("/logout", "typescript");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.header("Location")).endsWith("/goodbye");
        assertThat(response.header("Result")).isNull();
    }

    private static Response logout(String path) {
        return logout(path, "browser");
    }

    private static Response logout(String path, String source) {
        return RestAssured.given()
                .redirects()
                .follow(false)
                .header("source", source)
                .cookie(COOKIE, FormProgrammaticTestSupport.login(COOKIE))
                .post(path);
    }

    @ApplicationScoped
    static class Configuration {
        void configure(@Observes HttpSecurity http) {
            http.mechanism(new OtherMechanism());
        }
    }

    /** Ends its own session at the logout path, like the logout of an OpenID Connect provider. */
    static class OtherMechanism implements HttpAuthenticationMechanism {

        static final String COOKIE = "other-session";

        @Override
        public Uni<SecurityIdentity> authenticate(RoutingContext context, IdentityProviderManager manager) {
            if (context.normalizedPath().equals("/logout")) {
                if ("provider".equals(context.request().query())) {
                    return Uni.createFrom()
                            .failure(new AuthenticationRedirectException("https://provider.example.com/logout"));
                }
                context.response().addCookie(Cookie.cookie(COOKIE, "").setMaxAge(0));
            }
            return Uni.createFrom().nullItem();
        }

        @Override
        public Uni<ChallengeData> getChallenge(RoutingContext context) {
            return Uni.createFrom().nullItem();
        }

        @Override
        public Set<Class<? extends AuthenticationRequest>> getCredentialTypes() {
            return Set.of();
        }

        @Override
        public int getPriority() {
            return 2000;
        }
    }
}
