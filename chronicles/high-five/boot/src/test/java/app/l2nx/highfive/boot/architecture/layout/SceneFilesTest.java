/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.layout;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Spec 007 §10: branches that all append to one class conflict with each other. */
class SceneFilesTest {
    @Test
    void theClassOnTop_shouldHoldTheTestsOfTheServerOnly() throws ClassNotFoundException {
        final Class<?> top = Class.forName(
                "app.l2nx.highfive.boot.integration.HighFiveApplicationTest",
                false,
                getClass().getClassLoader());

        assertThat(Arrays.stream(top.getDeclaredClasses())
                        .filter(nested -> nested.isAnnotationPresent(Nested.class))
                        .filter(nested ->
                                !nested.getSuperclass().getSimpleName().endsWith("Scenes"))
                        .map(Class::getSimpleName))
                .as("a scene goes into the file of its group")
                .containsExactlyInAnyOrder("FirstEntry", "Start", "Management", "ClassesInPlay", "Countdown", "Stop");
    }
}
