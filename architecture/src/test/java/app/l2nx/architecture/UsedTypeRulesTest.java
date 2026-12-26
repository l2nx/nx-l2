/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.architecture.fixture.used.Consumed;
import app.l2nx.highfive.entity.actor.instance.Auctioneer;
import app.l2nx.highfive.entity.zone.type.NoPvPZone;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NaiaLock.NaiaLock;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UsedTypeRulesTest {
    private static final String FIXTURES = Consumed.class.getPackageName();

    private static List<String> violations(JavaClasses classes) {
        return UsedTypeRules.everyTypeHasAConsumer()
                .evaluate(classes)
                .getFailureReport()
                .getDetails();
    }

    private static boolean isReported(String fixture) {
        return violations(new ClassFileImporter().importPackages(FIXTURES)).stream()
                .anyMatch(violation -> violation.contains("<" + FIXTURES + "." + fixture + ">"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Consumed", "ConsumedForItsConstant"})
    void everyTypeHasAConsumer_shouldPass_whenAnotherTypeUsesIt(String fixture) {
        assertThat(isReported(fixture)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Lonely", "LonelyWithNested"})
    void everyTypeHasAConsumer_shouldFail_whenNoOtherTypeUsesIt(String fixture) {
        assertThat(isReported(fixture)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"EntryPoints", "Bean", "BeanOfAStereotype", "BoundSettings", "ExplainsAFailedStart"})
    void everyTypeHasAConsumer_shouldPass_whenSpringOrTheJvmFindsIt(String fixture) {
        assertThat(isReported(fixture)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(classes = {NaiaLock.class, Auctioneer.class, NoPvPZone.class})
    void everyTypeHasAConsumer_shouldPass_whenTheServerFindsItByName(Class<?> type) {
        assertThat(violations(new ClassFileImporter().importClasses(type))).isEmpty();
    }
}
