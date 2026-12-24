/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;

/** A setting copied while its reader is loaded stays as it was then, whatever {@code //reload config} reads later. */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class StaticConfigArchitectureTest {
    private static final String SETTINGS = "app.l2nx.highfive.config";
    /** The files are read from it once, at the start. */
    private static final String FOLDER_OF_THE_DATA = "DATAPACK_ROOT";
    /** Their settings say which commands there are at all, and commands are registered once, at the start. */
    private static final Set<String> REGISTRIES = Set.of("MasterHandler", "HomeBoard");

    @ArchTest
    static final ArchRule settings_shouldBeReadWhereTheyAreUsed =
            classes().that().resideOutsideOfPackage(SETTINGS + "..").should(readNoSettingWhileLoaded());

    private static ArchCondition<JavaClass> readNoSettingWhileLoaded() {
        return new ArchCondition<>("read no setting in a static initializer") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                type.getStaticInitializer().stream()
                        .flatMap(initializer -> initializer.getFieldAccesses().stream())
                        .filter(StaticConfigArchitectureTest::copiesASetting)
                        .forEach(access -> events.add(SimpleConditionEvent.violated(type, access.getDescription())));
            }
        };
    }

    /** A lambda reads the setting each time it is asked. */
    private static boolean copiesASetting(JavaFieldAccess access) {
        return access.getTargetOwner().getPackageName().startsWith(SETTINGS)
                && !access.isDeclaredInLambda()
                && !REGISTRIES.contains(access.getOriginOwner().getSimpleName())
                && !access.getName().equals(FOLDER_OF_THE_DATA);
    }
}
