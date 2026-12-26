/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture;

import static com.tngtech.archunit.library.freeze.FreezingArchRule.freeze;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx", importOptions = UsedTypeArchitectureTest.JarsOfTheModules.class)
class UsedTypeArchitectureTest {
    @ArchTest
    static final ArchRule everyTypeHasAConsumer = freeze(UsedTypeRules.everyTypeHasAConsumer());

    /** Not those of the libraries of the group {@code app.l2nx}, which come from a repository. */
    static final class JarsOfTheModules implements ImportOption {
        @Override
        public boolean includes(Location location) {
            return location.contains("/build/libs/");
        }
    }
}
