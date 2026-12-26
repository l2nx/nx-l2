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
import java.util.regex.Pattern;

@AnalyzeClasses(packages = "app.l2nx", importOptions = TestCodeArchitectureTest.TestCodeOfTheOtherModules.class)
class TestCodeArchitectureTest {
    @ArchTest
    static final ArchRule noDisabledTests = freeze(TestCodeRules.NO_DISABLED_TESTS);

    @ArchTest
    static final ArchRule noSleep = freeze(TestCodeRules.NO_SLEEP);

    static final class TestCodeOfTheOtherModules implements ImportOption {
        private static final Pattern TEST_CODE = Pattern.compile(".*/build/classes/java/(test|testFixtures)/.*");

        @Override
        public boolean includes(Location location) {
            // The fixtures of this module break the rules on purpose.
            return location.matches(TEST_CODE) && !location.contains("/architecture/build/");
        }
    }
}
