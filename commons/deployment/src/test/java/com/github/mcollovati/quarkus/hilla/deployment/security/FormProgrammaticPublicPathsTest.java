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

import io.quarkus.test.QuarkusExtensionTest;
import io.quarkus.vertx.http.security.Form;
import io.quarkus.vertx.http.security.HttpSecurity;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.jboss.shrinkwrap.api.asset.StringAsset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The login page, error page and post location are public, but not the paths below them. The login page at {@code /} and
 * the error page end with a slash.
 */
class FormProgrammaticPublicPathsTest {

    @RegisterExtension
    static final QuarkusExtensionTest config = FormProgrammaticTestSupport.extension(true, Configuration.class)
            .setArchiveProducer(() -> FormProgrammaticTestSupport.archive(
                            Configuration.class, HillaRouteSecurityTest.ClientOnlyApplication.class)
                    .addClass(HillaRouteSecurityTest.class)
                    .addAsResource(
                            new StringAsset("{\"productionMode\":true}"), "META-INF/VAADIN/config/flow-build-info.json")
                    .addAsResource(
                            new StringAsset("<!DOCTYPE html><html><head></head><body>App shell</body></html>"),
                            "META-INF/VAADIN/webapp/index.html")
                    .addAsResource(
                            // ClientOnlyApplication expects its own routes to be registered.
                            new StringAsset("""
                            [{"route":"protected", "loginRequired":true},
                             {"route":"auth/audit", "loginRequired":true},
                             {"route":"public"},
                             {"route":"admin", "rolesAllowed":["ADMIN"]},
                             {"route":"protected-wildcard/*", "loginRequired":true}]
                            """), "META-INF/VAADIN/file-routes.json"));

    @ParameterizedTest
    @ValueSource(strings = {"/", "/auth/", "/Custom-Check"})
    void formPaths_permitted(String path) throws ReflectiveOperationException {
        assertThat(FormProgrammaticTestSupport.policyPermits(path)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/protected", "/auth/audit", "/Custom-Check/child"})
    void pathsBelowFormPaths_notPermitted(String path) throws ReflectiveOperationException {
        assertThat(FormProgrammaticTestSupport.policyPermits(path)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/protected", "/auth/audit"})
    void protectedRoutes_anonymous_redirectToLoginPage(String path) {
        Response response = get(path);
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.header("Location")).endsWith(":" + RestAssured.port + "/");
    }

    @Test
    void loginPage_anonymous_served() {
        assertThat(get("/").statusCode()).isEqualTo(200);
    }

    private static Response get(String path) {
        return RestAssured.given().redirects().follow(false).accept("text/html").get(path);
    }

    @ApplicationScoped
    static class Configuration {
        void configure(@Observes HttpSecurity http) {
            http.mechanism(Form.builder()
                    .loginPage("/")
                    .errorPage("/auth/?error")
                    .postLocation("/Custom-Check")
                    .build());
        }
    }
}
