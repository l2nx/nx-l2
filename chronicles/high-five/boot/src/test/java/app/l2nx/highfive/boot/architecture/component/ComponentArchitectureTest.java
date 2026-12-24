/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.ComponentKey;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ComponentArchitectureTest {
    @ArchTest
    static final ArchRule plainState = ComponentRules.COMPONENTS_ARE_PLAIN_STATE;

    @ArchTest
    static final ArchRule onlyTheOwnerChanges = ComponentRules.ONLY_THE_OWNER_CHANGES_A_COMPONENT;

    /** Tests have keys of their own in the same JVM. */
    private static final int LEFT_FOR_TESTS = 32;

    @ArchTest
    static void everyKey_shouldFindANumber(JavaClasses classes) {
        final long keys = classes.stream()
                .flatMap(type -> type.getFields().stream())
                .filter(field -> field.getRawType().isEquivalentTo(ComponentKey.class))
                .count();

        assertThat(keys)
                .as("keys of components; more need another word in WorldObject and ComponentKey.MOST")
                .isPositive()
                .isLessThanOrEqualTo(ComponentKey.MOST - LEFT_FOR_TESTS);
    }
}
