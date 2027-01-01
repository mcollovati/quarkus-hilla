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

import io.quarkus.vertx.http.runtime.security.QuarkusHttpUser;
import io.vertx.core.Handler;
import io.vertx.ext.web.RoutingContext;

/**
 * Redirects requests to {@code vaadin.security.logout-path} to
 * {@code vaadin.security.post-logout-redirect-uri}, if it is set.
 * <p>
 * Installed as an HTTP filter that runs between authentication and authorization. An authentication
 * mechanism that handles the same logout path, for example to end its own session, is therefore called
 * first, and its response takes precedence over the redirect, also when it rejects the credentials of the
 * request.
 */
final class FormLogoutRedirectHandler implements Handler<RoutingContext> {

    private final String logoutPath;
    private final String redirectUri;

    /**
     * @param logoutPath the value of {@code vaadin.security.logout-path}
     * @param redirectUri the location to redirect to, or {@code null} to pass the request on
     */
    FormLogoutRedirectHandler(String logoutPath, String redirectUri) {
        this.logoutPath = logoutPath;
        this.redirectUri = redirectUri;
    }

    @Override
    public void handle(RoutingContext ctx) {
        if (redirectUri == null || !ctx.normalizedPath().equals(logoutPath)) {
            ctx.next();
            return;
        }
        // Without proactive authentication, the mechanisms are called only when the identity is requested.
        QuarkusHttpUser.getSecurityIdentity(ctx, null)
                .subscribe()
                .with(
                        ignored -> {
                            // A mechanism may still be writing its response.
                            if (!ctx.response().headWritten() && !ctx.response().ended()) {
                                ctx.redirect(redirectUri);
                            }
                        },
                        ignored -> {
                            // The Quarkus authentication failure handler has already answered the request.
                        });
    }
}
