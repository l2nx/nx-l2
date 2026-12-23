/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.time;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.boot.architecture.time.fixture.FileReads;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FileReadRulesTest {
    private static final ArchRule RULE = FileReadRules.noFileWhileTheWorldRuns("app.l2nx.highfive", Map.of());

    @ParameterizedTest
    @ValueSource(
            classes = {
                FileReads.AtAClick.class,
                FileReads.BehindAPrivateMethod.class,
                FileReads.InALambda.class,
                FileReads.LoadAtAClick.class,
                FileReads.InTheSwapOfAReload.class
            })
    void rule_shouldReport_whenAClickReachesTheDisk(Class<?> fixture) {
        assertThat(isViolatedBy(fixture)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(classes = {FileReads.AtTheLoad.class, FileReads.InTheBackgroundOfAReload.class})
    void rule_shouldPass_whenTheLoadReachesTheDisk(Class<?> fixture) {
        assertThat(isViolatedBy(fixture)).isFalse();
    }

    private static boolean isViolatedBy(Class<?> fixture) {
        return RULE.evaluate(new ClassFileImporter().importClasses(fixture)).hasViolation();
    }
}
