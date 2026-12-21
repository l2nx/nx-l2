/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component;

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
}
