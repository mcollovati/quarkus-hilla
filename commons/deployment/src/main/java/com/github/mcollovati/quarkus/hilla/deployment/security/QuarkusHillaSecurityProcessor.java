/*
 * Copyright 2025 Marco Collovati, Dario Götze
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
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.arc.deployment.BeanContainerBuildItem;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.arc.deployment.SyntheticBeansRuntimeInitBuildItem;
import io.quarkus.arc.processor.DotNames;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.annotations.Consume;
import io.quarkus.deployment.annotations.ExecutionTime;
import io.quarkus.deployment.annotations.Record;
import io.quarkus.deployment.builditem.RunTimeConfigurationDefaultBuildItem;
import io.quarkus.deployment.builditem.nativeimage.ReflectiveClassBuildItem;
import io.quarkus.undertow.deployment.ServletBuildItem;
import io.quarkus.undertow.deployment.ServletContextPathBuildItem;
import io.quarkus.vertx.http.deployment.FilterBuildItem;
import io.quarkus.vertx.http.deployment.HttpRootPathBuildItem;
import io.quarkus.vertx.http.deployment.PreRouterFinalizationBuildItem;
import io.quarkus.vertx.http.deployment.SecurityInformationBuildItem;
import io.quarkus.vertx.http.runtime.VertxHttpBuildTimeConfig;
import io.quarkus.vertx.http.runtime.security.FormAuthenticationMechanism;
import io.quarkus.vertx.http.runtime.security.HttpAuthenticationMechanism;
import io.quarkus.vertx.http.runtime.security.PersistentLoginManager;
import io.quarkus.vertx.http.runtime.security.SecurityHandlerPriorities;
import org.eclipse.microprofile.config.ConfigProvider;

import com.github.mcollovati.quarkus.hilla.deployment.security.HillaSecurityBuildItem.SecurityModel;
import com.github.mcollovati.quarkus.hilla.security.EndpointUtil;
import com.github.mcollovati.quarkus.hilla.security.HillaFormAuthenticationMechanism;
import com.github.mcollovati.quarkus.hilla.security.HillaSecurityPolicy;
import com.github.mcollovati.quarkus.hilla.security.HillaSecurityRecorder;
import com.github.mcollovati.quarkus.hilla.security.NavigationAccessControlProducer;
import com.github.mcollovati.quarkus.hilla.security.OidcLoginServlet;
import com.github.mcollovati.quarkus.hilla.security.QuarkusNavigationAccessControl;
import com.github.mcollovati.quarkus.hilla.security.VaadinSecurityConfig;

class QuarkusHillaSecurityProcessor {

    @BuildStep
    AuthFormBuildItem authFormEnabledBuildItem() {
        boolean authFormEnabled = ConfigProvider.getConfig()
                .getOptionalValue("quarkus.http.auth.form.enabled", Boolean.class)
                .orElse(false);
        return new AuthFormBuildItem(authFormEnabled);
    }

    /**
     * Detects the authentication mechanism that activates the security
     * integration. Form authentication takes precedence; otherwise OIDC, JWT
     * and Basic are taken from the security information Quarkus extensions
     * provide. Quarkus reports Basic only if {@code quarkus.http.auth.basic=true}
     * is set explicitly.
     */
    @BuildStep
    HillaSecurityBuildItem hillaSecurity(
            AuthFormBuildItem authForm, List<SecurityInformationBuildItem> securityInformation) {
        if (authForm.isEnabled()) {
            return new HillaSecurityBuildItem(SecurityModel.FORM);
        }
        return new HillaSecurityBuildItem(securityInformation.stream()
                .map(QuarkusHillaSecurityProcessor::toSecurityModel)
                .min(Comparator.naturalOrder())
                .orElse(SecurityModel.NONE));
    }

    static SecurityModel toSecurityModel(SecurityInformationBuildItem securityInformation) {
        return switch (securityInformation.getSecurityModel()) {
            case basic -> SecurityModel.BASIC;
            case oidc -> SecurityModel.OIDC;
            case jwt -> SecurityModel.JWT;
            // Not in scope: elytron OAuth2 opaque token validation.
            case oauth2 -> SecurityModel.NONE;
        };
    }

    @BuildStep
    void registerHillaSecurityPolicy(
            HillaSecurityBuildItem hillaSecurity, BuildProducer<AdditionalBeanBuildItem> beans) {
        if (hillaSecurity.isEnabled()) {
            beans.produce(AdditionalBeanBuildItem.builder()
                    .addBeanClasses(HillaSecurityPolicy.class, EndpointUtil.class)
                    .setDefaultScope(DotNames.APPLICATION_SCOPED)
                    .setUnremovable()
                    .build());
        }
    }

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerHillaFormAuthenticationMechanism(
            HillaSecurityBuildItem hillaSecurity,
            HillaSecurityRecorder recorder,
            BuildProducer<SyntheticBeanBuildItem> producer) {
        if (hillaSecurity.isFormAuthentication()) {
            producer.produce(SyntheticBeanBuildItem.configure(HillaFormAuthenticationMechanism.class)
                    .types(HttpAuthenticationMechanism.class)
                    .setRuntimeInit()
                    .scope(ApplicationScoped.class)
                    .alternative(true)
                    .priority(1)
                    .supplier(recorder.setupFormAuthenticationMechanism())
                    .done());
        }
    }

    // The pages and cookie settings of the form mechanism are read from fields, see FormLoginSettings.
    @BuildStep
    void registerFormMechanismForReflection(
            HillaSecurityBuildItem hillaSecurity, BuildProducer<ReflectiveClassBuildItem> reflectiveClasses) {
        if (hillaSecurity.isFormAuthentication()) {
            reflectiveClasses.produce(
                    ReflectiveClassBuildItem.builder(FormAuthenticationMechanism.class, PersistentLoginManager.class)
                            .fields()
                            .build());
        }
    }

    // Runs before authentication, see FormLogoutHandler.
    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    void registerFormLogoutHandler(
            HillaSecurityBuildItem hillaSecurity,
            HillaSecurityRecorder recorder,
            HttpRootPathBuildItem rootPath,
            BuildProducer<FilterBuildItem> filters) {
        if (hillaSecurity.isFormAuthentication()) {
            filters.produce(new FilterBuildItem(
                    recorder.formLogoutHandler(rootPath.getRootPath()), SecurityHandlerPriorities.AUTHENTICATION + 1));
        }
    }

    @BuildStep
    @Record(ExecutionTime.STATIC_INIT)
    void registerLazyAuthenticationFailureHandler(
            HillaSecurityBuildItem hillaSecurity,
            VertxHttpBuildTimeConfig httpConfig,
            HillaSecurityRecorder recorder,
            BuildProducer<FilterBuildItem> filters) {
        if (hillaSecurity.isEnabled()
                && !hillaSecurity.isFormAuthentication()
                && !httpConfig.auth().proactive()) {
            filters.produce(
                    FilterBuildItem.ofAuthenticationFailureHandler(recorder.lazyAuthenticationFailureHandler()));
        }
    }

    @BuildStep
    void registerOidcLoginServlet(
            HillaSecurityBuildItem hillaSecurity,
            VaadinSecurityConfig securityConfig,
            HttpRootPathBuildItem rootPath,
            ServletContextPathBuildItem contextPath,
            BuildProducer<ServletBuildItem> servlets,
            BuildProducer<RunTimeConfigurationDefaultBuildItem> configDefaults) {
        if (hillaSecurity.getSecurityModel() == SecurityModel.OIDC) {
            servlets.produce(
                    ServletBuildItem.builder(OidcLoginServlet.class.getName(), OidcLoginServlet.class.getName())
                            .addMapping(oidcLoginPath(securityConfig))
                            .addInitParam(OidcLoginServlet.APPLICATION_PATH, applicationPath(rootPath, contextPath))
                            .build());
            // Requiring authentication makes Quarkus redirect to the provider. The mechanism is selected,
            // since Basic authentication would otherwise answer first if it is enabled as well. The permission
            // is shared, so it applies in addition to the permissions of the application for this path.
            String permission = "quarkus.http.auth.permission.\"vaadin-oidc-login\".";
            String loginUrl = oidcLoginUrl(hillaSecurity, securityConfig, rootPath, contextPath);
            Map.of(
                            "paths", loginUrl.replace(",", "\\,"),
                            "policy", "authenticated",
                            "auth-mechanism", "code",
                            "shared", "true")
                    .forEach((name, value) ->
                            configDefaults.produce(new RunTimeConfigurationDefaultBuildItem(permission + name, value)));
        }
    }

    // The path as seen by the browser, or null if OIDC is not used.
    private static String oidcLoginUrl(
            HillaSecurityBuildItem hillaSecurity,
            VaadinSecurityConfig securityConfig,
            HttpRootPathBuildItem rootPath,
            ServletContextPathBuildItem contextPath) {
        return hillaSecurity.getSecurityModel() == SecurityModel.OIDC
                ? applicationPath(rootPath, contextPath) + oidcLoginPath(securityConfig)
                : null;
    }

    private static String applicationPath(HttpRootPathBuildItem rootPath, ServletContextPathBuildItem contextPath) {
        return withoutTrailingSlash(rootPath.getRootPath()) + withoutTrailingSlash(contextPath.getServletContextPath());
    }

    private static String withoutTrailingSlash(String path) {
        return path.replaceFirst("/+$", "");
    }

    private static String oidcLoginPath(VaadinSecurityConfig securityConfig) {
        String path = securityConfig.oidcLoginPath();
        return path.startsWith("/") ? path : "/" + path;
    }

    // The form mechanism bean is read after Quarkus has set up HTTP security, which fires the
    // HttpSecurity event that may configure it.
    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    @Consume(SyntheticBeansRuntimeInitBuildItem.class)
    @Consume(PreRouterFinalizationBuildItem.class)
    void configureHillaSecurityComponents(
            HillaSecurityBuildItem hillaSecurity,
            HillaSecurityRecorder recorder,
            BeanContainerBuildItem beanContainer) {
        if (hillaSecurity.isEnabled()) {
            recorder.configureHttpSecurityPolicy(beanContainer.getValue(), hillaSecurity.isFormAuthentication());
        }
    }

    @BuildStep
    @Record(ExecutionTime.RUNTIME_INIT)
    @Consume(SyntheticBeansRuntimeInitBuildItem.class)
    @Consume(PreRouterFinalizationBuildItem.class)
    void configureNavigationAccessControl(
            HillaSecurityBuildItem hillaSecurity,
            VaadinSecurityConfig securityConfig,
            HttpRootPathBuildItem rootPath,
            ServletContextPathBuildItem contextPath,
            HillaSecurityRecorder recorder,
            BeanContainerBuildItem beanContainer) {
        if (hillaSecurity.isEnabled()) {
            recorder.configureNavigationAccessControl(
                    beanContainer.getValue(),
                    securityConfig.navigationAccessControl().enabled(),
                    hillaSecurity.isFormAuthentication(),
                    oidcLoginUrl(hillaSecurity, securityConfig, rootPath, contextPath));
        }
    }

    @BuildStep
    void configureNavigationControlAccessCheckers(
            List<NavigationAccessCheckerBuildItem> accessCheckers, BuildProducer<AdditionalBeanBuildItem> beans) {
        beans.produce(AdditionalBeanBuildItem.builder()
                .addBeanClasses(accessCheckers.stream()
                        .map(item -> item.getAccessChecker().toString())
                        .toList())
                .setUnremovable()
                .setDefaultScope(DotNames.APPLICATION_SCOPED)
                .build());
    }

    @BuildStep
    void registerNavigationAccessControl(
            HillaSecurityBuildItem hillaSecurity, BuildProducer<AdditionalBeanBuildItem> beans) {
        if (hillaSecurity.isEnabled()) {
            beans.produce(AdditionalBeanBuildItem.builder()
                    .addBeanClasses(
                            NavigationAccessControlProducer.class, QuarkusNavigationAccessControl.Installer.class)
                    .setUnremovable()
                    .build());
        }
    }
}
