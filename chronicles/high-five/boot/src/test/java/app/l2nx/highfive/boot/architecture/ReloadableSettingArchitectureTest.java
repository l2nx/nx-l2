/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.Setting;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ReloadableSettingArchitectureTest {
    /** A bean made at the start would keep the old values after a reload: it takes a {@code Supplier}. */
    @ArchTest
    static void reloadableSettings_shouldNotBeHandedToAConstructor(JavaClasses classes) {
        final Set<JavaClass> reloadable = classes.stream()
                .flatMap(type -> type.getFields().stream())
                .filter(field -> field.getRawType().isEquivalentTo(Setting.class))
                .map(field -> field.getType())
                .filter(JavaParameterizedType.class::isInstance)
                .map(type -> ((JavaParameterizedType) type)
                        .getActualTypeArguments()
                        .getFirst()
                        .toErasure())
                .collect(Collectors.toSet());
        assertThat(reloadable).as("the settings a reload changes").isNotEmpty();

        final List<String> actual = classes.stream()
                .filter(type -> !type.isRecord())
                .flatMap(type -> type.getConstructors().stream())
                .filter(constructor ->
                        constructor.getRawParameterTypes().stream().anyMatch(reloadable::contains))
                .map(JavaConstructor::getFullName)
                .toList();

        assertThat(actual).isEmpty();
    }
}
