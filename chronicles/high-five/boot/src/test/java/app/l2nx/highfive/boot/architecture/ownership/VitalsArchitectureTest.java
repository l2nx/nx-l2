/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.ownership;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class VitalsArchitectureTest {
    /** The status only cuts them down to a maximum that has fallen, for the dead, whom {@link Health} leaves alone. */
    @ArchTest
    static final ArchRule onlyHealthChangesVitals = noClasses()
            .that()
            .doNotBelongToAnyOf(Health.class, CreatureStatus.class, PlayerStatus.class)
            .should()
            .callMethod(Vitals.class, "setHp", double.class, double.class)
            .orShould()
            .callMethod(Vitals.class, "setMp", double.class, double.class)
            .orShould()
            .callMethod(Vitals.class, "setCp", double.class, double.class)
            .because("viewers, regeneration and the stats that depend on the health learn of a change from Health");
}
