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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link FormLogoutHttpSessionRedirectTest} without proactive authentication. */
class FormLogoutHttpSessionRedirectLazyAuthTest {

    @RegisterExtension
    static final QuarkusExtensionTest config = FormLogoutHttpSessionRedirectTest.extension(false);

    private final FormLogoutHttpSessionRedirectTest tests = new FormLogoutHttpSessionRedirectTest();

    @BeforeAll
    static void setup() {
        FormLogoutHttpSessionRedirectTest.setup();
    }

    @AfterAll
    static void resetDestroyDuration() {
        FormLogoutHttpSessionRedirectTest.resetDestroyDuration();
    }

    @Test
    void logout_postLogoutRedirect_waitsForInvalidation() {
        tests.logout_postLogoutRedirect_waitsForInvalidation();
    }

    @Test
    void logout_otherMechanismRedirects_waitsForInvalidation() {
        tests.logout_otherMechanismRedirects_waitsForInvalidation();
    }
}
