/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Creature;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/** A text for a player is a {@code TextKey}, so that the player reads it in the own language. */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ServerTextArchitectureTest {
    /** Texts for GMs outside their commands, and three places whose words come from the datapack or a quest; it may only fall. */
    private static final int ENGLISH_TEXTS = 43;

    @ArchTest
    static void sendMessage_shouldBeForGmsOnly(JavaClasses classes) {
        assertThat(classes.stream()
                        .filter(type -> !type.getPackageName().contains(".commands.admin"))
                        .flatMap(type -> type.getMethodCallsFromSelf().stream())
                        .filter(ServerTextArchitectureTest::isEnglishText)
                        .map(JavaMethodCall::getDescription)
                        .toList())
                .hasSizeLessThanOrEqualTo(ENGLISH_TEXTS);
    }

    private static boolean isEnglishText(JavaMethodCall call) {
        return call.getName().equals("sendMessage")
                && call.getTargetOwner().isAssignableTo(Creature.class)
                && (call.getTarget().getRawParameterTypes().size() == 1);
    }
}
