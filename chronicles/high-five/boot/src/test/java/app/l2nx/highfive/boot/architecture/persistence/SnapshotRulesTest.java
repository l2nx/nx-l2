/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.boot.architecture.persistence.fixture.SnapshotFixtures;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SnapshotRulesTest {
    private static final JavaClasses FIXTURES =
            new ClassFileImporter().importClasses(SnapshotFixtures.class.getDeclaredClasses());

    private static boolean hasViolation(Class<?> snapshot) {
        return SnapshotRules.SNAPSHOTS_HOLD_VALUES_ONLY
                .evaluate(FIXTURES.that(equivalentTo(snapshot)))
                .hasViolation();
    }

    @Test
    void rule_shouldPass_whenTheSnapshotHoldsValues() {
        assertThat(hasViolation(SnapshotFixtures.OfValues.class)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(
            classes = {
                SnapshotFixtures.OfALiveObject.class,
                SnapshotFixtures.OfALiveObjectDeepInside.class,
                SnapshotFixtures.OfAMutableCollection.class,
                SnapshotFixtures.OfAnArray.class,
                SnapshotFixtures.OfALambda.class,
                SnapshotFixtures.NotFinal.class
            })
    void rule_shouldFail_whenSomethingInTheSnapshotMayChange(Class<?> snapshot) {
        assertThat(hasViolation(snapshot)).isTrue();
    }
}
