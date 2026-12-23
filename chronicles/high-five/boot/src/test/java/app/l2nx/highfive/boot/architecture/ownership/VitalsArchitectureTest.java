/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.ownership;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.implement;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.actor.Door;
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

    /** Neither the modules nor the creatures of a siege; a door is one of the two kinds that can be damaged. */
    @ArchTest
    static final ArchRule damageKnowsNoSiege = noClasses()
            .that()
            .belongToAnyOf(Damage.class, DamageRule.class, Health.class, Vitals.class)
            .should()
            .dependOnClassesThat(
                    resideInAPackage("..siege..").or(implement(DamageRule.class).and(not(belongToAnyOf(Door.class)))))
            .because("a door, a flag or a ward says for itself who may damage it, through DamageRule");
}
