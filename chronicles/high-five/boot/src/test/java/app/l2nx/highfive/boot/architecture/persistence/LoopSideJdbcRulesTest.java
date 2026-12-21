/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.boot.architecture.persistence.fixture.LoopSideJdbcFixtures;
import app.l2nx.highfive.boot.architecture.persistence.fixture.loop.LoopJdbcFixtures;
import app.l2nx.highfive.boot.architecture.persistence.fixture.parts.PartFactoryFixtures;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LoopSideJdbcRulesTest {
    private static final ArchRule RULE =
            LoopSideJdbcRules.loopSideTouchesNoDatabase(List.of(LoopSideJdbcFixtures.LoopSide.class.getName()));

    private static boolean hasViolation(Class<?>... loopSide) {
        final JavaClasses classes = new ClassFileImporter().importClasses(loopSide);
        return RULE.evaluate(classes).hasViolation();
    }

    @Nested
    class LoopSideTouchesNoDatabase {
        @ParameterizedTest(name = "{0}")
        @ValueSource(
                classes = {
                    LoopSideJdbcFixtures.UsesJdbcClient.class,
                    LoopSideJdbcFixtures.UsesJdbcTemplate.class,
                    LoopSideJdbcFixtures.UsesDataSource.class,
                    LoopSideJdbcFixtures.UsesRepository.class
                })
        void rule_shouldReport_whenAnImplementationReachesTheDatabase(Class<?> fixture) {
            assertThat(hasViolation(fixture)).isTrue();
        }

        @Test
        void rule_shouldReport_whenAClassNestedInAnImplementationReachesTheDatabase() {
            assertThat(hasViolation(
                            LoopSideJdbcFixtures.HoldsJdbcInANestedClass.class,
                            LoopSideJdbcFixtures.HoldsJdbcInANestedClass.Rows.class))
                    .isTrue();
        }

        @Test
        void rule_shouldPass_whenTheImplementationTouchesNoDatabase() {
            assertThat(hasViolation(LoopSideJdbcFixtures.Clean.class)).isFalse();
        }

        @Test
        void rule_shouldNotCheck_aClassThatImplementsNoLoopSideInterface() {
            assertThat(hasViolation(LoopSideJdbcFixtures.Clean.class, LoopSideJdbcFixtures.NotLoopSide.class))
                    .isFalse();
        }

        @Test
        void rule_shouldFail_whenNoImplementationIsFound() {
            final JavaClasses classes = new ClassFileImporter().importClasses(LoopSideJdbcFixtures.NotLoopSide.class);

            assertThatThrownBy(() -> RULE.evaluate(classes))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("failed to check any classes");
        }
    }

    @Nested
    class PartFactoriesWriteOnlyThroughPartWriters {
        private static final ArchRule PART_RULE =
                LoopSideJdbcRules.partFactoriesWriteOnlyThroughPartWriters(PartFactoryFixtures.class.getPackageName());

        private static boolean hasViolation(Class<?>... classes) {
            return PART_RULE
                    .evaluate(new ClassFileImporter().importClasses(classes))
                    .hasViolation();
        }

        @Test
        void rule_shouldPass_whenAFactoryReadsThroughARepository() {
            assertThat(hasViolation(
                            PartFactoryFixtures.ReadsThroughTheRepository.class,
                            PartFactoryFixtures.RowRepository.class))
                    .isFalse();
        }

        @Test
        void rule_shouldReport_whenAFactoryWritesThroughARepository() {
            assertThat(hasViolation(
                            PartFactoryFixtures.WritesThroughTheRepository.class,
                            PartFactoryFixtures.RowRepository.class))
                    .isTrue();
        }

        @Test
        void rule_shouldReport_whenAFactoryHoldsAJdbcType() {
            assertThat(hasViolation(PartFactoryFixtures.HoldsJdbcClient.class)).isTrue();
        }

        @Test
        void rule_shouldNotCheck_aClassThatBuildsNoPart() {
            assertThat(hasViolation(
                            PartFactoryFixtures.ReadsThroughTheRepository.class,
                            PartFactoryFixtures.NotAPartFactory.class))
                    .isFalse();
        }
    }

    @Nested
    class NoJdbcOnLoopThreads {
        private static final ArchRule LOOP_RULE =
                LoopSideJdbcRules.noJdbcOnLoopThreads(LoopJdbcFixtures.class.getPackageName(), Map.of());

        private static boolean hasViolation(Class<?> caller) {
            return LOOP_RULE
                    .evaluate(new ClassFileImporter().importClasses(caller, LoopJdbcFixtures.RowRepository.class))
                    .hasViolation();
        }

        @Test
        void rule_shouldReport_whenAMethodCallsARepositoryDirectly() {
            assertThat(hasViolation(LoopJdbcFixtures.ReadsOnTheLoop.class)).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(classes = {LoopJdbcFixtures.ReadsInALambda.class, LoopJdbcFixtures.ReadsInTheStartupPass.class})
        void rule_shouldPass_whenTheCallIsInALambdaOrAStartupPassMethod(Class<?> caller) {
            assertThat(hasViolation(caller)).isFalse();
        }
    }
}
