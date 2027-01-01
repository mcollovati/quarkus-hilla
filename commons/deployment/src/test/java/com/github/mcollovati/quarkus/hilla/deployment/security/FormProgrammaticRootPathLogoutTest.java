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
import java.net.HttpCookie;

import io.quarkus.test.QuarkusExtensionTest;
import io.quarkus.vertx.http.security.Form;
import io.quarkus.vertx.http.security.HttpSecurity;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.assertj.core.api.Assertions.assertThat;

/** Below an HTTP root path, browsers store a form cookie without Path at a directory that includes the root path. */
class FormProgrammaticRootPathLogoutTest {

    private static final String COOKIE = "quarkus-credential";

    @RegisterExtension
    static final QuarkusExtensionTest config = FormProgrammaticTestSupport.extension(true, Configuration.class)
            .overrideConfigKey("quarkus.http.root-path", "/mount")
            .overrideConfigKey("vaadin.security.logout-path", "/mount/logout");

    @BeforeAll
    static void setupUsers() {
        FormProgrammaticTestSupport.setupUsers();
    }

    @Test
    void logout_implicitCookiePath_expiresPostDirectoryBelowRootPath() {
        // Quarkus sets the REST Assured base path to the root path.
        String credential = FormProgrammaticTestSupport.login(COOKIE);

        Response response = FormProgrammaticTestSupport.logout(COOKIE, credential);

        assertThat(FormProgrammaticTestSupport.setCookies(response))
                .filteredOn(header -> header.startsWith(COOKIE + "=;") && header.contains("Max-Age=0"))
                .extracting(header -> HttpCookie.parse(header).get(0).getPath())
                .containsExactlyInAnyOrder("/mount", "/");
    }

    @ApplicationScoped
    static class Configuration {
        void configure(@Observes HttpSecurity http) {
            http.mechanism(
                    Form.builder().loginPage("/custom-login").cookiePath(null).build());
        }
    }
}
