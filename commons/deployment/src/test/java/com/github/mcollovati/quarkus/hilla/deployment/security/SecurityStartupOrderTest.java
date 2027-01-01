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

import java.lang.reflect.Method;
import java.util.Arrays;

import io.quarkus.deployment.annotations.Consume;
import io.quarkus.deployment.annotations.Produce;
import io.quarkus.deployment.builditem.ServiceStartBuildItem;
import io.quarkus.vertx.http.deployment.PreRouterFinalizationBuildItem;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The steps that apply the form login settings run after the {@code HttpSecurity} event and before the HTTP port opens.
 * <p>
 * Checks the declared order: without it, Quarkus may still happen to run the steps in the right order, so a running
 * application does not show that it is missing.
 */
class SecurityStartupOrderTest {

    @ParameterizedTest
    @ValueSource(strings = {"configureHillaSecurityComponents", "configureNavigationAccessControl"})
    void formLoginSteps_runBetweenHttpSecurityAndServerStart(String buildStep) {
        Method method = Arrays.stream(QuarkusHillaSecurityProcessor.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(buildStep))
                .findFirst()
                .orElseThrow();

        assertThat(method.getAnnotationsByType(Consume.class))
                .extracting(Consume::value)
                .contains(PreRouterFinalizationBuildItem.class);
        assertThat(method.getAnnotationsByType(Produce.class))
                .extracting(Produce::value)
                .contains(ServiceStartBuildItem.class);
    }
}
