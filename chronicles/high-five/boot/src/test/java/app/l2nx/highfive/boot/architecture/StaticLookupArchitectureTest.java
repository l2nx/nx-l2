/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnitAccess;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/** A class that takes its collaborators through the constructor says what it needs; {@code getInstance()} hides it. */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class StaticLookupArchitectureTest {
    private static final int STATIC_LOOKUPS = 4_257;

    @ArchTest
    static void staticLookups_shouldNotGrow(JavaClasses classes) {
        final long actual = classes.stream()
                .flatMap(type -> type.getCodeUnitAccessesFromSelf().stream())
                .filter(StaticLookupArchitectureTest::isStaticLookup)
                .count();

        // The step "Pinned sizes" of the CI finds this line.
        System.out.println("getInstance() calls: " + actual);
        assertThat(actual)
                .as("calls of getInstance() of our own classes, two on one line counted once; never raise the limit:"
                        + " take the bean through the constructor. After a delivery that removes some, lower"
                        + " StaticLookupArchitectureTest.STATIC_LOOKUPS to the number found")
                .isLessThanOrEqualTo(STATIC_LOOKUPS);
    }

    private static boolean isStaticLookup(JavaCodeUnitAccess<?> access) {
        return access.getTargetOwner().getPackageName().startsWith("app.l2nx.")
                && access.getName().equals("getInstance")
                && access.getTarget().getRawParameterTypes().isEmpty();
    }
}
