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

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.codeborne.selenide.WebDriverRunner;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.github.mcollovati.quarkus.testing.AbstractTest;

import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static org.assertj.core.api.Assertions.assertThat;

/** Logs in through the authorization code flow of an OpenID Connect test server. */
@QuarkusTest
@TestProfile(OidcWebAppProfile.class)
class OidcLoginTest extends AbstractTest {

    private static final Pattern FORM_FIELD = Pattern.compile("name=\"([^\"]+)\"[^>]*value=\"([^\"]*)\"");

    @TestHTTPResource("/")
    URI baseUri;

    @AfterEach
    void clearBrowser() {
        WebDriverRunner.closeWebDriver();
    }

    @Test
    void navigationToProtectedView_anonymous_logsInAndReturnsToView() {
        openAndWait(getTestUrl() + "flow-public", () -> $("#authenticated-link"));

        $("#authenticated-link").click();
        login();

        $("#authenticated-view").shouldBe(visible);
        assertThat(WebDriverRunner.url()).isEqualTo(getTestUrl() + "flow-authenticated?tab=details");
    }

    @Test
    void protectedViewUrl_anonymous_logsInAndReturnsToView() {
        openAndWait(getTestUrl() + "flow-authenticated", () -> $("#login"));

        login();

        $("#authenticated-view").shouldBe(visible);
    }

    private static void login() {
        $("#login").shouldBe(visible);
        $("[name=username]").setValue("alice");
        $("#login").click();
    }

    @Test
    void navigationToViewAtLoginPath_missingRole_isDenied() {
        openAndWait(getTestUrl() + "flow-authenticated", () -> $("#login"));
        login();
        $("#authenticated-view").shouldBe(visible);

        $("#login-path-link").click();

        $("#login-path-view").shouldNot(exist);
        $("#authenticated-view").shouldNot(exist);
    }

    @Test
    void loginPath_anonymous_redirectsToProvider() throws Exception {
        HttpResponse<String> response = get(newClient(), baseUri.resolve("/oidc/login"));

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(location(response).getPath()).isEqualTo("/auth/realms/quarkus");
    }

    @Test
    void loginPath_withoutStoredView_returnsToApplicationRoot() throws Exception {
        HttpClient client = newClient();
        HttpResponse<String> form = get(client, location(get(client, baseUri.resolve("/oidc/login"))));
        assertThat(form.statusCode()).isEqualTo(200);
        StringBuilder query = new StringBuilder("/login?username=alice");
        Matcher fields = FORM_FIELD.matcher(form.body());
        while (fields.find()) {
            if (!fields.group(2).isEmpty() && !fields.group(1).equals("username")) {
                query.append('&').append(fields.group(1)).append('=').append(fields.group(2));
            }
        }

        URI callback = location(get(client, form.uri().resolve(query.toString())));
        URI login = location(get(client, callback));
        assertThat(login).hasPath("/oidc/login").hasNoQuery();
        assertThat(location(get(client, login))).hasPath("/");
    }

    @Test
    void publicPaths_anonymous_areNotChallenged() throws Exception {
        assertThat(get(newClient(), baseUri.resolve("/flow-public")).statusCode())
                .isEqualTo(200);
        assertThat(get(newClient(), baseUri.resolve("/unknown.json")).statusCode())
                .isNotIn(302, 401);
    }

    private static HttpClient newClient() {
        return HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .build();
    }

    private static HttpResponse<String> get(HttpClient client, URI uri) throws IOException, InterruptedException {
        return client.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static URI location(HttpResponse<?> response) {
        return response.uri()
                .resolve(response.headers().firstValue("Location").orElseThrow(() -> new AssertionError(response)));
    }
}
