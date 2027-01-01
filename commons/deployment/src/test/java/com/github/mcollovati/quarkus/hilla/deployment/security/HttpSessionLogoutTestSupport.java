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

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.SessionScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionAttributeListener;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.io.IOException;
import java.io.Serializable;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.communication.PushConnection;
import com.vaadin.flow.shared.communication.PushMode;
import io.quarkus.arc.Arc;
import io.quarkus.runtime.BlockingOperationControl;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static org.assertj.core.api.Assertions.assertThat;

/** Creates servlet sessions and records what happens when they are destroyed. */
final class HttpSessionLogoutTestSupport {

    static final String SESSION_COOKIE = "JSESSIONID";
    static final String SERVLET_PATH = "/http-session";

    private HttpSessionLogoutTestSupport() {}

    static Class<?>[] classes() {
        return new Class<?>[] {
            HttpSessionLogoutTestSupport.class,
            OwnerServlet.class,
            SessionBean.class,
            FailingListener.class,
            FailingListener.Mode.class,
            OpenPushConnection.class,
            VaadinObserver.class,
            DestroyedSessions.class
        };
    }

    /** Creates a servlet session that belongs to the given owner and returns its id. */
    static String createSession(String path, String cookieName, String owner) {
        Response response = RestAssured.given().queryParam("owner", owner).get(path);
        assertThat(response.statusCode()).isEqualTo(200);
        String sessionId = response.getCookie(cookieName);
        assertThat(sessionId)
                .as("session cookie, headers: %s", response.headers())
                .isNotBlank();
        assertThat(owner(path, cookieName, sessionId)).isEqualTo(owner);
        return sessionId;
    }

    static String createSession(String owner) {
        return createSession(SERVLET_PATH, SESSION_COOKIE, owner);
    }

    /** The owner stored in the session with the given id, or {@code none} if there is no such session. */
    static String owner(String path, String cookieName, String sessionId) {
        return RestAssured.given().cookie(cookieName, sessionId).get(path).asString();
    }

    static String owner(String sessionId) {
        return owner(SERVLET_PATH, SESSION_COOKIE, sessionId);
    }

    static RequestSpecification request() {
        return RestAssured.given().redirects().follow(false);
    }

    /** Stores the owner in the servlet session. Without an owner parameter it only reads the session. */
    @WebServlet(SERVLET_PATH)
    public static class OwnerServlet extends HttpServlet {

        @Inject
        SessionBean sessionBean;

        @Override
        protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
            String owner = request.getParameter("owner");
            if (owner != null) {
                HttpSession session = request.getSession(true);
                session.setAttribute("owner", owner);
                sessionBean.setOwner(owner);
            }
            HttpSession session = request.getSession(false);
            response.getWriter().print(session == null ? "none" : session.getAttribute("owner"));
        }
    }

    /** What the destroy callbacks of the sessions have recorded. */
    static final class DestroyedSessions {
        static final List<String> BEAN_OWNERS = new CopyOnWriteArrayList<>();
        static final List<String> VAADIN_EVENTS = new CopyOnWriteArrayList<>();

        /** How long the session bean takes to be destroyed. */
        static volatile Duration beanDestroyDuration = Duration.ZERO;

        private DestroyedSessions() {}
    }

    @SessionScoped
    public static class SessionBean implements Serializable {

        private String owner;

        public void setOwner(String owner) {
            this.owner = owner;
        }

        @PreDestroy
        void destroy() throws InterruptedException {
            Thread.sleep(DestroyedSessions.beanDestroyDuration.toMillis());
            DestroyedSessions.BEAN_OWNERS.add(owner + ", blocking allowed: "
                    + BlockingOperationControl.isBlockingAllowed() + ", request context active: "
                    + Arc.container().requestContext().isActive());
        }
    }

    /** An application listener that fails when a session is destroyed. */
    @WebListener
    public static class FailingListener implements HttpSessionListener, HttpSessionAttributeListener {

        enum Mode {
            NEVER,
            /** With an {@link Error}, before Undertow removes the attributes of the session. */
            SESSION_DESTROYED,
            /** With an exception, after Undertow has removed the Vaadin session, but before it is notified. */
            VAADIN_SESSION_REMOVED
        }

        static volatile Mode mode = Mode.NEVER;

        @Override
        public void sessionDestroyed(HttpSessionEvent event) {
            if (mode == Mode.SESSION_DESTROYED) {
                throw new NoClassDefFoundError("Expected by the test");
            }
        }

        @Override
        public void attributeRemoved(HttpSessionBindingEvent event) {
            if (mode == Mode.VAADIN_SESSION_REMOVED && event.getValue() instanceof VaadinSession) {
                throw new IllegalStateException("Expected by the test");
            }
        }
    }

    static class OpenPushConnection implements PushConnection {

        private boolean connected = true;

        @Override
        public void push() {}

        @Override
        public void disconnect() {
            connected = false;
            DestroyedSessions.VAADIN_EVENTS.add("push disconnected");
        }

        @Override
        public boolean isConnected() {
            return connected;
        }
    }

    /** Opens a UI with a push connection in every Vaadin session. */
    @Singleton
    static class VaadinObserver {
        void onServiceInit(@Observes ServiceInitEvent event) {
            event.getSource().addSessionInitListener(init -> {
                // In test mode, Vaadin answers the bootstrap request with a page that waits for the
                // development server, so a request does not create a UI.
                VaadinSession session = init.getSession();
                UI ui = new UI();
                ui.getInternals().setSession(session);
                ui.doInit(init.getRequest(), session.getNextUIid(), "test");
                session.addUI(ui);
                ui.getPushConfiguration().setPushMode(PushMode.AUTOMATIC);
                ui.getInternals().setPushConnection(new OpenPushConnection());
                DestroyedSessions.VAADIN_EVENTS.add("UI opened");
                ui.addDetachListener(detach -> DestroyedSessions.VAADIN_EVENTS.add("UI detached"));
            });
            event.getSource()
                    .addSessionDestroyListener(
                            destroyed -> DestroyedSessions.VAADIN_EVENTS.add("Vaadin session destroyed"));
        }
    }
}
