/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.boot.architecture.component.fixture.duel.Nested;
import app.l2nx.highfive.boot.architecture.component.fixture.duel.model.Components;
import app.l2nx.highfive.boot.architecture.component.fixture.duel.system.Owner;
import app.l2nx.highfive.boot.architecture.component.fixture.trade.Intruder;
import app.l2nx.highfive.boot.architecture.component.fixture.trade.Reader;
import app.l2nx.highfive.boot.architecture.component.fixture.trade.ReferringIntruder;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ComponentRulesTest {
    private static boolean hasViolation(ArchRule rule, Class<?>... classes) {
        return rule.evaluate(new ClassFileImporter().importClasses(classes)).hasViolation();
    }

    @Test
    void plainState_shouldPass_whenTheComponentHoldsItsStateOnly() {
        assertThat(hasViolation(ComponentRules.COMPONENTS_ARE_PLAIN_STATE, Components.Sound.class))
                .isFalse();
    }

    @ParameterizedTest
    @ValueSource(
            classes = {
                Components.NotFinal.class,
                Components.KnowsPlayer.class,
                Components.KnowsScript.class,
                Components.StartsTimer.class,
                Components.KnowsPacket.class,
                Components.KnowsRepository.class,
                Components.KnowsSystem.class,
                Components.StartsBackgroundTimer.class
            })
    void plainState_shouldFail_whenTheComponentKnowsTheGame(Class<?> component) {
        assertThat(hasViolation(ComponentRules.COMPONENTS_ARE_PLAIN_STATE, component))
                .isTrue();
    }

    @Test
    void plainState_shouldPass_whenTheRootHoldsAPlainComponentInside() {
        assertThat(hasViolation(ComponentRules.COMPONENTS_ARE_PLAIN_STATE, withNested(Nested.Sound.class)))
                .isFalse();
    }

    @Test
    void plainState_shouldFail_whenTheComponentInsideTheRootKnowsTheGame() {
        assertThat(hasViolation(ComponentRules.COMPONENTS_ARE_PLAIN_STATE, withNested(Nested.KnowsPlayer.class)))
                .isTrue();
    }

    private static Class<?>[] withNested(Class<?> root) {
        return Stream.concat(Stream.of(root), Stream.of(root.getDeclaredClasses()))
                .toArray(Class<?>[]::new);
    }

    @Test
    void ownerRule_shouldPass_whenTheSliceChangesAndOthersReadTheView() {
        assertThat(hasViolation(
                        ComponentRules.ONLY_THE_OWNER_CHANGES_A_COMPONENT,
                        Components.Sound.class,
                        Components.WinsView.class,
                        Owner.class,
                        Reader.class))
                .isFalse();
    }

    @ParameterizedTest
    @ValueSource(classes = {Intruder.class, ReferringIntruder.class})
    void ownerRule_shouldFail_whenAnotherSliceChangesTheComponent(Class<?> intruder) {
        assertThat(hasViolation(
                        ComponentRules.ONLY_THE_OWNER_CHANGES_A_COMPONENT,
                        Components.Sound.class,
                        Components.WinsView.class,
                        intruder))
                .isTrue();
    }
}
