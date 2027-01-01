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
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.jboss.shrinkwrap.api.asset.StringAsset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.assertj.core.api.Assertions.assertThat;

/** Logout finds the servlet session below an HTTP root path and a servlet context path, with a custom cookie name. */
class FormLogoutHttpSessionContextPathTest {

    private static final String SESSION_COOKIE = "APPSESSION";
    private static final String SERVLET_PATH = "/root/app" + HttpSessionLogoutTestSupport.SERVLET_PATH;

    @RegisterExtension
    static final QuarkusExtensionTest config = FormProgrammaticTestSupport.extension(true)
            .overrideConfigKey("quarkus.http.root-path", "/root")
            .overrideConfigKey("quarkus.servlet.context-path", "/app")
            .overrideConfigKey("vaadin.security.logout-path", "/root/app/logout")
            .overrideConfigKey("vaadin.security.post-logout-redirect-uri", "/goodbye")
            .setLogRecordPredicate(record -> record.getLoggerName().endsWith(".HttpSessionInvalidator"))
            .assertLogRecords(records -> assertThat(records).isEmpty())
            .setArchiveProducer(() -> FormProgrammaticTestSupport.archive(HttpSessionLogoutTestSupport.classes())
                    .addAsManifestResource(new StringAsset("""
                                    <web-app>
                                      <session-config>
                                        <cookie-config><name>APPSESSION</name></cookie-config>
                                      </session-config>
                                    </web-app>
                                    """), "web.xml"));

    @Test
    void logout_rootAndContextPath_invalidatesSessionAndRedirects() {
        // The test URL already contains the root path.
        RestAssured.basePath = "";
        String sessionId = HttpSessionLogoutTestSupport.createSession(SERVLET_PATH, SESSION_COOKIE, "first-user");

        Response response = HttpSessionLogoutTestSupport.request()
                .cookie(SESSION_COOKIE, sessionId)
                .post("/root/app/logout");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.header("Location")).endsWith("/goodbye");
        assertThat(HttpSessionLogoutTestSupport.owner(SERVLET_PATH, SESSION_COOKIE, sessionId))
                .isEqualTo("none");
    }
}
