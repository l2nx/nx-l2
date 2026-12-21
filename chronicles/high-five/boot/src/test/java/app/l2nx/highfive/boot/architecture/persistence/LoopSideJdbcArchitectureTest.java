/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class LoopSideJdbcArchitectureTest {
    @ArchTest
    static final ArchRule noJdbcOnLoopThreads = LoopSideJdbcRules.NO_JDBC_ON_LOOP_THREADS;

    @ArchTest
    static final ArchRule mailLoopSideTouchesNoDatabase = LoopSideJdbcRules.MAIL_LOOP_SIDE_TOUCHES_NO_DATABASE;

    @ArchTest
    static final ArchRule aggregatesTouchNoDatabase = LoopSideJdbcRules.AGGREGATES_TOUCH_NO_DATABASE;

    @ArchTest
    static final ArchRule characterPartFactoriesWriteOnlyThroughPartWriters =
            LoopSideJdbcRules.CHARACTER_PART_FACTORIES_WRITE_ONLY_THROUGH_PART_WRITERS;
}
