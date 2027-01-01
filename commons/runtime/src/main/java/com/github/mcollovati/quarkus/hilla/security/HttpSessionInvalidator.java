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

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.vaadin.flow.server.VaadinSession;
import io.netty.handler.codec.http.cookie.Cookie;
import io.netty.handler.codec.http.cookie.ServerCookieDecoder;
import io.undertow.server.session.Session;
import io.undertow.servlet.api.Deployment;
import io.undertow.servlet.api.ThreadSetupHandler;
import io.vertx.core.Future;
import io.vertx.core.http.HttpHeaders;
import io.vertx.ext.web.RoutingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Invalidates the servlet sessions of a request outside the servlet container.
 * <p>
 * The servlet session holds the Vaadin session. Invalidating it closes the open UIs, including their
 * push connections, and destroys the session scoped beans.
 */
final class HttpSessionInvalidator {

    private static final Logger LOGGER = LoggerFactory.getLogger(HttpSessionInvalidator.class);

    private final Deployment deployment;
    private final ThreadSetupHandler.Action<Void, Session> invalidateAction;

    HttpSessionInvalidator(Deployment deployment) {
        this.deployment = deployment;
        // Undertow sets up the thread for the destroy listeners only when a session times out. Without an
        // exchange, the setup activates the CDI request context for the duration of the call.
        this.invalidateAction = deployment.createThreadSetupAction((exchange, session) -> {
            invalidate(session);
            return null;
        });
    }

    /**
     * Logs a warning if browsers do not send the session cookie to the logout path. The session of the
     * user is then unknown on logout and cannot be invalidated.
     *
     * @param logoutPath the value of {@code vaadin.security.logout-path}
     */
    void checkLogoutPath(String logoutPath) {
        String cookiePath =
                deployment.getServletContext().getSessionCookieConfig().getPath();
        if (cookiePath != null && !isSentTo(cookiePath, logoutPath)) {
            LOGGER.warn(
                    "Logout does not invalidate the HTTP session: vaadin.security.logout-path={} is outside the path {} "
                            + "of the session cookie. Set vaadin.security.logout-path to a path below it.",
                    logoutPath,
                    cookiePath);
        }
    }

    // Path matching of RFC 6265, section 5.1.4.
    private static boolean isSentTo(String cookiePath, String requestPath) {
        return requestPath.equals(cookiePath)
                || requestPath.startsWith(cookiePath.endsWith("/") ? cookiePath : cookiePath + "/");
    }

    /**
     * Invalidates the sessions whose cookies are sent with the request.
     * <p>
     * Runs on a worker thread, because the destroy listeners of the application may block. A listener that
     * fails does not fail the returned future: the session is no longer available at that point.
     *
     * @param ctx the request
     * @return a future that completes on the context of the request when the sessions are invalidated
     */
    Future<Void> invalidate(RoutingContext ctx) {
        String cookieName =
                deployment.getServletContext().getSessionCookieConfig().getName();
        // Session cookies with different paths may share the name. They are read from the header, because
        // the Vert.x request keeps only the first cookie of a name.
        Set<String> sessionIds = ctx.request().headers().getAll(HttpHeaders.COOKIE).stream()
                .flatMap(header -> ServerCookieDecoder.STRICT.decodeAll(header).stream())
                .filter(cookie -> cookie.name().equals(cookieName))
                .map(Cookie::value)
                .collect(Collectors.toSet());
        if (sessionIds.isEmpty()) {
            return Future.succeededFuture();
        }
        return ctx.vertx()
                .executeBlocking(
                        () -> {
                            sessionIds.forEach(this::invalidate);
                            return null;
                        },
                        false)
                .<Void>mapEmpty()
                .onFailure(error -> LOGGER.error("Failed to invalidate the HTTP session on logout", error));
    }

    private void invalidate(String sessionId) {
        Session session = deployment.getSessionManager().getSession(sessionId);
        if (session == null) {
            return;
        }
        try {
            invalidateAction.call(null, session);
        } catch (Exception | Error e) {
            if (deployment.getSessionManager().getSession(sessionId) == null) {
                // A failing destroy listener, or a concurrent invalidation or timeout.
                LOGGER.warn("The HTTP session was invalidated on logout, but not all of its listeners completed", e);
            } else {
                LOGGER.error("Failed to invalidate the HTTP session on logout", e);
            }
        }
    }

    // Undertow stops at the first failing listener, so the Vaadin session may not learn that it is unbound
    // and would keep its UIs and push connections. Destroying a closed Vaadin session again has no effect.
    private static void invalidate(Session session) {
        List<VaadinSession> vaadinSessions = session.getAttributeNames().stream()
                .map(session::getAttribute)
                .filter(VaadinSession.class::isInstance)
                .map(VaadinSession.class::cast)
                .toList();
        try {
            session.invalidate(null);
        } catch (RuntimeException | Error e) {
            for (VaadinSession vaadinSession : vaadinSessions) {
                // Without a service, the session was deserialized and never used.
                if (vaadinSession.getService() != null) {
                    vaadinSession.getService().fireSessionDestroy(vaadinSession);
                }
            }
            throw e;
        }
    }
}
