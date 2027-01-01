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

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.http.Cookie;
import io.vertx.core.http.CookieSameSite;
import io.vertx.ext.web.RoutingContext;

/**
 * Expires the authentication cookie on requests to {@code vaadin.security.logout-path}.
 * <p>
 * Installed as an HTTP filter that runs before authentication, so the logout neither depends on the
 * order of the authentication mechanisms nor on a successful authentication. A form mechanism set up
 * with {@code HttpSecurity} is in the Quarkus mechanism chain twice, and restoring the identity from
 * the cookie may fail, for example for a deleted account.
 * <p>
 * The authentication cookie of the request is expired before authentication, so the form mechanisms
 * find no credential: the logout request is anonymous, and the cookie is neither restored nor renewed.
 * <p>
 * The cookie is expired here with its domain, because {@code FormAuthenticationMechanism.logout} does
 * not set it (https://github.com/quarkusio/quarkus/issues/58042).
 * <p>
 * The request continues to authentication, so that another mechanism can handle the same logout path.
 * {@link FormLogoutRedirectHandler} redirects afterwards.
 * <p>
 * Only the form mechanism that Quarkus provides as CDI bean is supported. The cookie of a further form
 * mechanism added with {@code HttpSecurity} is not expired.
 * <p>
 * The filter runs outside the servlet container, where the servlet session is not available from the
 * request. It is therefore invalidated with {@link HttpSessionInvalidator}.
 */
final class FormLogoutHandler implements Handler<RoutingContext> {

    private final HillaFormAuthenticationMechanism.Config config;
    private final Supplier<Set<CookieScope>> effectiveScopes;
    private final Function<RoutingContext, Future<Void>> httpSessionInvalidator;
    private volatile Set<CookieScope> cookieScopes;

    FormLogoutHandler(HillaFormAuthenticationMechanism.Config config) {
        this(config, Set::of);
    }

    FormLogoutHandler(HillaFormAuthenticationMechanism.Config config, Supplier<Set<CookieScope>> effectiveScopes) {
        this(config, effectiveScopes, ctx -> Future.succeededFuture());
    }

    /**
     * @param config the logout settings and the cookie of the {@code quarkus.http.auth.form.*} properties
     * @param effectiveScopes the cookie scopes of the form mechanism Quarkus uses, read on the first logout,
     *     or empty to expire the cookie of the properties
     * @param httpSessionInvalidator invalidates the servlet sessions of the request, called unless
     *     {@code vaadin.security.logout-invalidate-session} is {@code false}
     */
    FormLogoutHandler(
            HillaFormAuthenticationMechanism.Config config,
            Supplier<Set<CookieScope>> effectiveScopes,
            Function<RoutingContext, Future<Void>> httpSessionInvalidator) {
        this.config = config;
        this.effectiveScopes = effectiveScopes;
        this.httpSessionInvalidator = httpSessionInvalidator;
    }

    @Override
    public void handle(RoutingContext ctx) {
        if (!ctx.normalizedPath().equals(config.logoutPath())) {
            ctx.next();
            return;
        }
        boolean secureRequest = ctx.request().isSSL();
        Set<CookieScope> scopes = cookieScopes();
        Set<String> neutralizedNames = new LinkedHashSet<>();
        // Vert.x shares the request and response cookie jar. Neutralize incoming credentials once per
        // name before adding any expiry, so a later scope cannot mutate an already queued deletion.
        for (CookieScope scope : scopes) {
            if (neutralizedNames.add(scope.name())) {
                for (Cookie requestCookie : ctx.request().cookies(scope.name())) {
                    scope.applyExpired(requestCookie, secureRequest);
                }
            }
        }
        for (CookieScope scope : scopes) {
            expire(ctx, scope, secureRequest);
        }
        if (!config.invalidateSessions()) {
            ctx.next();
            return;
        }
        if (ctx.session() != null) {
            ctx.session().destroy();
        }
        // The request continues after the invalidation, so that no response is sent before it and a
        // following request cannot continue the session.
        httpSessionInvalidator.apply(ctx).onComplete(ignored -> ctx.next());
    }

    /**
     * The cookie scopes to expire.
     *
     * @return the scopes of the form mechanism Quarkus uses, or the scope of the
     *     {@code quarkus.http.auth.form.*} properties if they cannot be read
     */
    Set<CookieScope> cookieScopes() {
        Set<CookieScope> scopes = cookieScopes;
        if (scopes == null) {
            scopes = effectiveScopes.get();
            if (scopes.isEmpty()) {
                scopes = Set.of(CookieScope.of(config));
            }
            cookieScopes = scopes;
        }
        return scopes;
    }

    private static void expire(RoutingContext ctx, CookieScope scope, boolean secureRequest) {
        // Request cookies carry no path or domain, and the cookie is absent when the logout path is outside
        // the cookie path. The expired cookie is therefore always sent with the configured scope. Request
        // cookies have already been neutralized. Fresh response cookies are keyed by name, path and domain.
        ctx.response().addCookie(scope.applyExpired(Cookie.cookie(scope.name(), ""), secureRequest));
    }

    /**
     * The scope of an authentication cookie.
     *
     * @param name the cookie name
     * @param path the cookie path
     * @param domain the cookie domain, or {@code null} for a host-only cookie
     * @param httpOnly whether the cookie is HttpOnly
     * @param sameSite the SameSite attribute
     */
    record CookieScope(String name, String path, String domain, boolean httpOnly, CookieSameSite sameSite) {

        static CookieScope of(HillaFormAuthenticationMechanism.Config config) {
            return new CookieScope(
                    config.cookieName(),
                    config.cookiePath(),
                    config.cookieDomain(),
                    config.httpOnlyCookie(),
                    config.cookieSameSite());
        }

        CookieScope withPath(String path) {
            return new CookieScope(name, path, domain, httpOnly, sameSite);
        }

        Cookie applyExpired(Cookie cookie, boolean secureRequest) {
            return cookie.setValue("")
                    .setMaxAge(0)
                    .setPath(path)
                    .setDomain(domain)
                    .setSecure(secureRequest || requiresSecure())
                    .setHttpOnly(httpOnly)
                    .setSameSite(sameSite);
        }

        // Browsers reject these cookies without the Secure attribute, also when expiring them.
        private boolean requiresSecure() {
            return name.startsWith("__Host-") || name.startsWith("__Secure-") || sameSite == CookieSameSite.NONE;
        }
    }
}
