/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.architecture.fixture.TestCodeFixtures;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TestCodeRulesTest {
    private static boolean hasViolation(ArchRule rule, Class<?> fixture) {
        return rule.evaluate(new ClassFileImporter().importClasses(fixture)).hasViolation();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {TestCodeFixtures.DisabledClass.class, TestCodeFixtures.DisabledMethod.class})
    void noDisabledTests_shouldFail_whenATestIsSwitchedOff(Class<?> fixture) {
        assertThat(hasViolation(TestCodeRules.NO_DISABLED_TESTS, fixture)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            classes = {
                TestCodeFixtures.ThreadSleep.class,
                TestCodeFixtures.ThreadSleepInALambda.class,
                TestCodeFixtures.TimeUnitSleep.class,
                TestCodeFixtures.SleepByReference.class
            })
    void noSleep_shouldFail_whenATestSleeps(Class<?> fixture) {
        assertThat(hasViolation(TestCodeRules.NO_SLEEP, fixture)).isTrue();
    }

    @Test
    void rules_shouldPass_whenATestRunsAndWaitsForACondition() {
        assertThat(hasViolation(TestCodeRules.NO_DISABLED_TESTS, TestCodeFixtures.WaitsForACondition.class))
                .isFalse();
        assertThat(hasViolation(TestCodeRules.NO_SLEEP, TestCodeFixtures.WaitsForACondition.class))
                .isFalse();
    }
}
