/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.playerclass.PlayerClasses;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/**
 * The component rules see who changes {@code ClassSet}, not who calls the slice that does it. A change of a class is
 * more than the class, so nobody but the slice {@code subclass} begins one.
 */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class PlayerClassesArchitectureTest {
    private static final String CHANGES = "set.*|put|remove";

    @ArchTest
    static void changes_shouldComeFromTheActions_orFromANewCharacter(JavaClasses classes) {
        assertThat(classes.get(PlayerClasses.class).getMethodCallsToSelf().stream()
                        .filter(call -> call.getName().matches(CHANGES))
                        .map(call -> call.getOriginOwner().getPackageName() + "."
                                + call.getOriginOwner().getSimpleName() + "."
                                + call.getOrigin().getName())
                        .filter(caller -> !caller.startsWith("app.l2nx.highfive.subclass."))
                        .distinct())
                .containsExactly("app.l2nx.highfive.entity.actor.Player.create");
    }
}
