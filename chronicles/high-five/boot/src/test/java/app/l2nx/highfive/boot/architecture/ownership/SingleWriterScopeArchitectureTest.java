/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.ownership;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx", importOptions = ImportOption.DoNotIncludeTests.class)
class SingleWriterScopeArchitectureTest {
    @ArchTest
    static final ArchRule onlyInGameCode = SingleWriterRules.ONLY_IN_GAME_CODE;
}
