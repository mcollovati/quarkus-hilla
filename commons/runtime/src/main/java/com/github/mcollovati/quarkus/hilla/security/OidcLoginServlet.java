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

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.vaadin.flow.server.auth.NavigationAccessControl;
import io.quarkus.arc.Arc;
import io.quarkus.security.identity.SecurityIdentity;
import org.eclipse.microprofile.config.Config;

/**
 * Starts the OpenID Connect login for navigation within the application.
 * <p>
 * Flow navigation is not an HTTP request for the target view, so Quarkus cannot answer it with a
 * redirect to the provider. {@link NavigationAccessControl} opens the path of this servlet instead,
 * which requires authentication through a Quarkus HTTP permission of the extension. Once the user is logged in, the servlet
 * returns to the view the access control stored in the session.
 */
public class OidcLoginServlet extends HttpServlet {

    /**
     * Init parameter with the path of the application, without a trailing slash.
     */
    public static final String APPLICATION_PATH = "application-path";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Not the principal of the request, which is missing without proactive authentication.
        if (Arc.container().instance(SecurityIdentity.class).get().isAnonymous()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        String view = null;
        HttpSession session = request.getSession(false);
        if (session != null) {
            view = (String) session.getAttribute(NavigationAccessControl.SESSION_STORED_REDIRECT);
            session.removeAttribute(NavigationAccessControl.SESSION_STORED_REDIRECT);
            session.removeAttribute(NavigationAccessControl.SESSION_STORED_REDIRECT_ABSOLUTE);
        }
        response.setHeader("Cache-Control", "no-store");
        // Not sendRedirect, which adds the scheme and host of the request. They may be wrong behind a proxy.
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", getInitParameter(APPLICATION_PATH) + toPath(view));
    }

    /**
     * Converts a view location to a path below the application root. Leading slashes are reduced to one,
     * since browsers read {@code //host} as another site.
     *
     * @param view the location relative to the application root, or {@code null}
     * @return the path, with characters that are not allowed in a URL encoded
     */
    static String toPath(String view) {
        StringBuilder path = new StringBuilder("/");
        if (view == null) {
            return path.toString();
        }
        for (byte value : view.replaceFirst("^[/\\\\]+", "").getBytes(StandardCharsets.UTF_8)) {
            int character = value & 0xff;
            if (character <= ' ' || character >= 0x7f || "\"<>\\^`{|}".indexOf(character) >= 0) {
                path.append(String.format("%%%02X", character));
            } else {
                path.append((char) character);
            }
        }
        return path.toString();
    }

    /**
     * Checks whether the default OIDC tenant logs users in at the provider. Applications that only accept
     * bearer tokens cannot start a login.
     *
     * @param config the runtime configuration
     * @return {@code true} for the {@code web-app} and {@code hybrid} application types
     */
    static boolean isCodeFlow(Config config) {
        if (!config.getOptionalValue("quarkus.oidc.tenant-enabled", Boolean.class)
                .orElse(true)) {
            return false;
        }
        // The well-known providers, for example GitHub, are web applications by default.
        String defaultType = config.getOptionalValue("quarkus.oidc.provider", String.class)
                .map(provider -> "web-app")
                .orElse("service");
        String type = config.getOptionalValue("quarkus.oidc.application-type", String.class)
                .orElse(defaultType)
                .toLowerCase(Locale.ROOT)
                .replace('_', '-');
        return type.equals("web-app") || type.equals("hybrid");
    }
}
