/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.time;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class FileReadArchitectureTest {
    @ArchTest
    static final ArchRule noFileWhileTheWorldRuns = FileReadRules.NO_FILE_WHILE_THE_WORLD_RUNS;

    @ArchTest
    static final ArchRule onlyTheReaderParsesXml = FileReadRules.ONLY_THE_READER_PARSES_XML;
}
